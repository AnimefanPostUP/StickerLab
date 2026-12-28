package com.subspace.stickerlab.ui.editor

import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.KeyboardDoubleArrowLeft
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.BoneKey
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.KeyEase
import com.subspace.stickerlab.ui.common.SegmentedBar

private val TL_LABEL = 62.dp
private val TL_RULER = 18.dp
private val TL_ROW = 24.dp

/** The color of the record button (and of the frame around the view while recording). */
val RECORD_RED = Color(0xFFE53935)

/**
 * The timeline of the Bone Editor's Animate mode, under the bone view: transport (play, key to key,
 * record, key here, delete, rest pose, loop), one row per animated bone (and the one picked) with
 * its keyframes as diamonds, and the blending of the picked key on its left and right side.
 *
 * Tap or drag the ruler to go to a frame; tap a diamond to pick it (and go there), drag it to move
 * it; tap a row to pick the bone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoneTimeline(tool: BoneTool, el: Element, doc: AnimDoc, vm: EditorViewModel, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val index by vm.index.collectAsStateWithLifecycle()
    val playing by vm.playing.collectAsStateWithLifecycle()
    val boneSystem = el.boneSystem
    val anim = boneSystem.anim
    val frames = doc.output.frames.coerceAtLeast(1)
    val picked = tool.selectedBone?.takeIf { boneSystem.bone(it) != null }
    // the animated bones, and the picked one even without keys
    val rows = boneSystem.bones.filter { b -> b.id == picked || anim.track(b.id) != null }
    val key = picked?.let { anim.track(it)?.keys?.firstOrNull { k -> k.id == tool.selectedKey } }
    val framesNow by rememberUpdatedState(frames)
    val rowsNow by rememberUpdatedState(rows)
    val animNow by rememberUpdatedState(anim)
    val toolNow by rememberUpdatedState(tool)

    Column(modifier.fillMaxWidth().background(c.surfaceContainerLow).padding(horizontal = 6.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TlButton(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pause" else "Play", false) { vm.setPlaying(!playing) }
            FrameButtons(vm, doc.markers.isNotEmpty())
            TlButton(Icons.Filled.SkipPrevious, "Previous keyframe of the bone", false, enabled = picked != null) { vm.stepBoneKey(-1) }
            TlButton(Icons.Filled.SkipNext, "Next keyframe of the bone", false, enabled = picked != null) { vm.stepBoneKey(1) }
            TlButton(
                Icons.Filled.FiberManualRecord, if (tool.record) "Recording: grab a bone and move it (tap to stop)" else "Record: then grab a bone and move it",
                tool.record, tint = RECORD_RED, activeBg = RECORD_RED,
            ) { vm.setRecording(!tool.record) }
            TlButton(Icons.Filled.Add, "Keyframe for the bone at the playhead", false, enabled = picked != null) { picked?.let(vm::animKeyHere) }
            TlButton(Icons.Filled.Delete, "Delete the keyframe", false, enabled = key != null) { key?.let { vm.deleteBoneKey(picked!!, it.id) } }
            TlButton(Icons.Filled.Replay, "Rest pose: every animated bone back to rest at the playhead", false, enabled = anim.tracks.isNotEmpty()) { vm.animRestPose() }
            TlButton(Icons.Filled.Loop, if (anim.loop) "Loops smoothly (the last keyframe blends into the first)" else "Does not loop (holds the last keyframe)", anim.loop) { vm.setAnimLoop(el.id, !anim.loop) }
            TlButton(
                Icons.Filled.Waves,
                if (anim.physics) "Physics follows the animation (the keyed pose is the rest pose the motion swings around)" else "Physics works on the rest pose (the keys are added on top); tap: physics follows the animation",
                anim.physics,
            ) { vm.setAnimPhysics(el.id, !anim.physics) }
            Text(
                "%d / %d".format(index + 1, frames), fontSize = 10.sp, color = c.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterVertically).padding(start = 4.dp),
            )
        }
        // the rows
        val height = TL_RULER + TL_ROW * rows.size.coerceAtLeast(1)
        Row(Modifier.fillMaxWidth().height(height.coerceAtMost(TL_RULER + TL_ROW * 4)).verticalScroll(rememberScrollState())) {
            Column(Modifier.width(TL_LABEL)) {
                Spacer(Modifier.height(TL_RULER))
                if (rows.isEmpty()) Text("Pick a bone", fontSize = 9.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp))
                rows.forEach { b ->
                    Row(
                        Modifier.height(TL_ROW).fillMaxWidth().clickable { vm.selectBone(el.id, b.id) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(boneSystem.colorOf(b.id))))
                        Text(
                            " " + boneSystem.nameOf(b), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (b.id == picked) c.onSurface else c.onSurfaceVariant,
                            fontWeight = if (b.id == picked) androidx.compose.ui.text.font.FontWeight.SemiBold else null,
                        )
                    }
                }
            }
            Canvas(
                Modifier.weight(1f).height(height).clip(RoundedCornerShape(4.dp)).background(c.surfaceVariant.copy(alpha = 0.45f))
                    .pointerInput(Unit) {
                        fun frameAt(x: Float) = Math.round(x / size.width.coerceAtLeast(1) * framesNow - 0.5f).coerceIn(0, framesNow - 1)
                        fun timeAt(x: Float) = (Math.round(x / size.width.coerceAtLeast(1) * framesNow).coerceIn(0, framesNow - 1)) / framesNow.toFloat()
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            val rulerPx = TL_RULER.toPx(); val rowPx = TL_ROW.toPx()
                            val row = ((down.position.y - rulerPx) / rowPx).toInt()
                            val bone = rowsNow.getOrNull(row)?.takeIf { down.position.y >= rulerPx }
                            val hit = bone?.let { b ->
                                animNow.track(b.id)?.keys?.minByOrNull { kotlin.math.abs(it.time * size.width - down.position.x) }
                                    ?.takeIf { kotlin.math.abs(it.time * size.width - down.position.x) < 14.dp.toPx() }
                            }
                            if (bone != null) vm.selectBone(toolNow.elementId, bone.id)
                            if (hit != null) vm.seekBoneKey(bone!!.id, hit.id)
                            else vm.seek(frameAt(down.position.x))
                            var moved = false
                            while (true) {
                                val e = awaitPointerEvent()
                                val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) { ch.consume(); break }
                                if ((ch.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                                if (moved) {
                                    if (hit != null) vm.updateBoneKey(bone!!.id, hit.id, live = true) { it.copy(time = timeAt(ch.position.x).coerceIn(0f, com.subspace.stickerlab.data.BoneAnim.MAX_TIME)) }
                                    else vm.seek(frameAt(ch.position.x))
                                }
                                ch.consume()
                            }
                            if (moved && hit != null) vm.commit()
                        }
                    },
            ) {
                // frame ticks
                val step = when { frames <= 24 -> 1; frames <= 60 -> 5; else -> 10 }
                for (f in 0..frames) {
                    if (f % step != 0 && f != frames) continue
                    val x = f / frames.toFloat() * size.width
                    val major = f % (step * 2) == 0
                    drawLine(c.onSurfaceVariant.copy(alpha = 0.5f), Offset(x, TL_RULER.toPx() * (if (major) 0.45f else 0.7f)), Offset(x, TL_RULER.toPx()), 1.dp.toPx())
                }
                rows.forEachIndexed { r, b ->
                    val top = TL_RULER.toPx() + r * TL_ROW.toPx()
                    val col = Color(boneSystem.colorOf(b.id))
                    if (b.id == picked) drawRect(col.copy(alpha = 0.12f), Offset(0f, top), androidx.compose.ui.geometry.Size(size.width, TL_ROW.toPx()))
                    // the curve of the turn, faint
                    anim.curve(b.id)?.first?.let { v ->
                        val p = Path()
                        v.forEachIndexed { i, y ->
                            val px = i / (v.size - 1f) * size.width
                            val py = top + 3.dp.toPx() + (1f - y) * (TL_ROW.toPx() - 6.dp.toPx())
                            if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                        }
                        drawPath(p, col.copy(alpha = 0.55f), style = Stroke(1.2.dp.toPx()))
                    }
                    anim.track(b.id)?.keys?.forEach { k -> diamond(k, top + TL_ROW.toPx() / 2, col, k.id == tool.selectedKey && b.id == picked) }
                }
                // the playhead
                val x = (index + 0.5f) / frames * size.width
                drawLine(c.error, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx())
            }
        }
        if (key != null && picked != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("◀", fontSize = 11.sp, color = c.onSurfaceVariant)
                SegmentedBar(KeyEase.entries.map { it.label }, key.left.ordinal, Modifier.weight(1f)) { i -> vm.updateBoneKey(picked, key.id) { it.copy(left = KeyEase.entries[i]) } }
                Text("▶", fontSize = 11.sp, color = c.onSurfaceVariant)
                SegmentedBar(KeyEase.entries.map { it.label }, key.right.ordinal, Modifier.weight(1f)) { i -> vm.updateBoneKey(picked, key.id) { it.copy(right = KeyEase.entries[i]) } }
            }
        }
    }
}

/** A keyframe: a diamond (square when its blending is linear on both sides, round when constant on both), bigger when picked. */
private fun DrawScope.diamond(k: BoneKey, cy: Float, col: Color, picked: Boolean) {
    val cx = k.time * size.width
    val r = (if (picked) 7.5f else 5.5f).dp.toPx()
    val shape = when {
        k.left == KeyEase.CONSTANT && k.right == KeyEase.CONSTANT -> 1
        k.left == KeyEase.LINEAR && k.right == KeyEase.LINEAR -> 2
        else -> 0
    }
    val path = Path().apply {
        when (shape) {
            1 -> addRect(androidx.compose.ui.geometry.Rect(cx - r * 0.75f, cy - r * 0.75f, cx + r * 0.75f, cy + r * 0.75f))
            2 -> addOval(androidx.compose.ui.geometry.Rect(cx - r * 0.85f, cy - r * 0.85f, cx + r * 0.85f, cy + r * 0.85f))
            else -> { moveTo(cx, cy - r); lineTo(cx + r, cy); lineTo(cx, cy + r); lineTo(cx - r, cy); close() }
        }
    }
    drawPath(path, Color.Black.copy(alpha = 0.6f), style = Stroke(3.dp.toPx()))
    drawPath(path, if (picked) Color.White else col)
    if (picked) drawPath(path, col, style = Stroke(1.5.dp.toPx()))
}

/**
 * Goes through the loop's frames: one back or on, and a jump back or on (how far: the last button; from marker to marker too).
 * [playing] set: the play button between them.
 */
@Composable
internal fun FrameButtons(vm: EditorViewModel, markers: Boolean, playing: Boolean? = null) {
    val prefs by vm.appPrefs.settings.collectAsState()
    val by = prefs.timelineJump
    val far = if (by == 0) "marker" else "$by frames"
    val jump = { dir: Int -> if (by == 0) vm.jumpMarker(dir) else vm.stepFrame(dir * by) }
    TlButton(Icons.Filled.KeyboardDoubleArrowLeft, "Jump back: $far", false, enabled = by > 0 || markers) { jump(-1) }
    TlButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "One frame back", false) { vm.stepFrame(-1) }
    if (playing != null) TlButton(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pause the timeline" else "Play the timeline", false) { vm.setPlaying(!playing) }
    TlButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "One frame on", false) { vm.stepFrame(1) }
    TlButton(Icons.Filled.KeyboardDoubleArrowRight, "Jump on: $far", false, enabled = by > 0 || markers) { jump(1) }
    Box {
        var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        Box(
            Modifier.height(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClickLabel = "How far the jump buttons go") { open = true }.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) { Text(if (by == 0) "⚑ ▾" else "$by ▾", fontSize = 12.sp) }
        androidx.compose.material3.DropdownMenu(open, { open = false }) {
            for (n in listOf(2, 5, 10, 25, 0)) androidx.compose.material3.DropdownMenuItem(
                text = { Text(if (n == 0) "Marker to marker" else "$n frames", fontSize = 13.sp) },
                trailingIcon = { if (n == by) Icon(Icons.Filled.Check, "Chosen", Modifier.size(16.dp)) },
                onClick = { open = false; vm.appPrefs.update { it.copy(timelineJump = n) } },
            )
        }
    }
}

@Composable
private fun TlButton(
    icon: ImageVector, label: String, checked: Boolean, enabled: Boolean = true,
    tint: Color = Color.Unspecified, activeBg: Color = Color.Unspecified, onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val bg = when {
        checked && activeBg != Color.Unspecified -> activeBg
        checked -> c.primary
        else -> c.secondaryContainer
    }
    val fg = when {
        checked -> if (activeBg != Color.Unspecified) Color.White else c.onPrimary
        tint != Color.Unspecified -> tint
        else -> c.onSecondaryContainer
    }
    Box(
        Modifier.size(32.dp).clip(CircleShape).background(bg.copy(alpha = if (enabled) 1f else 0.4f)).clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(18.dp), tint = fg.copy(alpha = if (enabled) 1f else 0.4f)) }
}
