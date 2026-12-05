package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.Rig
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.SegmentedBar
import com.subspace.stickerlab.ui.common.Tracks

/**
 * The rig tool's hover panel (Bend / Jiggle), in four modes:
 * - Bones: add joints (tap empty room, or drag one out of the box: it joins the selected joint),
 *   move them, delete them (trash), take their bones away.
 * - Cut: swipe across bones to cut them; or Connect: join two joints by a new bone.
 * - Brush: paint stiffness / springiness / limit, up or down (relative) or toward a value (set).
 * - Wire: tap a bone, set its values with sliders.
 */
@Composable
fun ColumnScope.RigPanel(
    tool: RigTool,
    rig: Rig,
    trashHot: Boolean,
    /** The effect's angle limit (0..1) while its angle limits are on; null = off. */
    limit: Float?,
    vm: EditorViewModel,
    /** The joint being dragged out of the box (root coordinates; null = no drag). */
    onJointDrag: (Offset?) -> Unit,
    onJointDrop: (Offset) -> Unit,
    onTrashRect: (Rect) -> Unit,
) {
    val onTool: ((RigTool) -> RigTool) -> Unit = vm::setRigTool
    // add / delete first: always in reach, in every mode
    JointTools(tool, trashHot, vm, onJointDrag, onJointDrop, onTrashRect)
    // the modes: one switch, set apart from the rest
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.secondaryContainer)
            .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f), RoundedCornerShape(18.dp)).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        RigMode.entries.forEach { m ->
            val sel = tool.mode == m
            Row(
                Modifier.weight(1f).height(32.dp).clip(RoundedCornerShape(15.dp))
                    .background(if (sel) MaterialTheme.colorScheme.secondary else Color.Transparent)
                    .clickable { onTool { it.copy(mode = m) } },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                val tint = if (sel) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSecondaryContainer
                Icon(
                    when (m) {
                        RigMode.BONES -> Icons.Filled.AccountTree; RigMode.CUT -> Icons.Filled.ContentCut
                        RigMode.BRUSH -> Icons.Filled.Brush; RigMode.WIRE -> Icons.Filled.Cable
                    },
                    null, Modifier.size(15.dp), tint = tint,
                )
                Spacer(Modifier.width(4.dp))
                Text(m.label, fontSize = 11.sp, color = tint, maxLines = 1)
            }
        }
    }
    when (tool.mode) {
        RigMode.BONES -> Hint(
            "Tap empty room (or drag a joint out of the box) for a new joint: it joins the selected one. " +
                "Tap a joint to select it, drag it to move it, onto the trash to delete it.",
        )
        RigMode.CUT -> {
            SegmentedBar(listOf("Cut", "Connect"), if (tool.connect) 1 else 0, Modifier.fillMaxWidth()) { i -> onTool { it.copy(connect = i == 1) } }
            Hint(
                if (tool.connect) "Drag from one joint to another (or tap one, then the other) to join them by a new bone. " +
                    "A bone that would close a loop is left out of the motion."
                else "Swipe across bones to cut them (or tap one).",
            )
        }
        RigMode.BRUSH -> BrushMode(tool, limit != null, onTool)
        RigMode.WIRE -> WireMode(tool, rig, limit, vm)
    }
    Hint("Pinch to zoom out: the sticker and its joints are shown past the frame too.")
}

@Composable
private fun JointTools(
    tool: RigTool,
    trashHot: Boolean,
    vm: EditorViewModel,
    onJointDrag: (Offset?) -> Unit,
    onJointDrop: (Offset) -> Unit,
    onTrashRect: (Rect) -> Unit,
) {
    val drag by rememberUpdatedState(onJointDrag)
    val drop by rememberUpdatedState(onJointDrop)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // the joint box: drag a joint out of it onto the preview
        var boxPos by remember { mutableStateOf(Offset.Zero) }
        var pos by remember { mutableStateOf(Offset.Zero) }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .onGloballyPositioned { boxPos = it.positionInRoot() }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { o -> pos = boxPos + o; drag(pos) },
                        onDragEnd = { drop(pos); drag(null) },
                        onDragCancel = { drag(null) },
                    ) { ch, d -> ch.consume(); pos += d; drag(pos) }
                },
            verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(18.dp).clip(CircleShape).background(Color.White).border(3.dp, Color(0xFFFFB300), CircleShape))
            Text("+ Add", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        // the trash: drop a joint on it, or tap to delete the selected joint
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
                .background(if (trashHot) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer)
                .onGloballyPositioned { onTrashRect(it.boundsInRoot()) }
                .clickable(enabled = tool.selectedJoint != null) { vm.rigDeleteJoint() },
        ) {
            Icon(Icons.Filled.Delete, "Delete joint", Modifier.size(20.dp), tint = if (trashHot) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer)
            Text("Delete", fontSize = 10.sp, color = if (trashHot) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer)
        }
        Column(Modifier.weight(1f)) {
            OutlinedButton(
                onClick = { vm.rigUnlinkJoint() }, enabled = tool.selectedJoint != null,
                modifier = Modifier.height(32.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
            ) {
                Icon(Icons.Filled.LinkOff, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Take its bones away", fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun BrushMode(tool: RigTool, limitsOn: Boolean, onTool: ((RigTool) -> RigTool) -> Unit) {
    val channel = if (tool.channel == BrushChannel.LIMIT && !limitsOn) BrushChannel.STIFFNESS else tool.channel
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        BrushChannel.entries.filter { it != BrushChannel.LIMIT || limitsOn }.forEach { c ->
            FilterChip(channel == c, { onTool { it.copy(channel = c) } }, label = { Text(c.label, fontSize = 11.sp) }, modifier = Modifier.height(30.dp))
        }
    }
    SegmentedBar(BrushOp.entries.map { it.label }, tool.op.ordinal, Modifier.fillMaxWidth()) { i -> onTool { it.copy(op = BrushOp.entries[i]) } }
    val (lo, hi) = when (channel) {
        BrushChannel.STIFFNESS -> "Wobbly" to "Stiff"
        BrushChannel.SPRING -> "Calm" to "Springy"
        BrushChannel.LIMIT -> "Less room" to "More room"
    }
    if (tool.op == BrushOp.RELATIVE) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // strengthening = green, weakening = red
            PolarityButton("+ $hi", tool.more, Color(0xFF2E7D32)) { onTool { it.copy(more = true) } }
            PolarityButton("− $lo", !tool.more, Color(0xFFC62828)) { onTool { it.copy(more = false) } }
        }
    } else {
        CompactSlider(
            "Target", tool.target, (if (channel == BrushChannel.LIMIT) 0.05f else 0f)..1f, 0.5f,
            { v -> onTool { it.copy(target = v) } }, {},
            valueText = { v -> "%.0f%% (%s)".format(v * 100, if (v < 0.5f) lo.lowercase() else hi.lowercase()) },
            track = Tracks.Plain,
        )
    }
    CompactSlider(
        "Strength", tool.strength, 0.05f..1f, 0.5f, { v -> onTool { it.copy(strength = v) } }, {},
        valueText = { v -> "%.0f%%".format(v * 100) }, track = Tracks.Plain,
    )
    Hint(
        if (tool.op == BrushOp.RELATIVE) "Paint over bones: each stroke makes them ${if (tool.more) hi.lowercase() else lo.lowercase()}, by the strength."
        else "Paint over bones: they move toward the target, the stronger the brush the closer each stroke gets.",
    )
}

@Composable
private fun WireMode(tool: RigTool, rig: Rig, limit: Float?, vm: EditorViewModel) {
    val bone = rig.bones.firstOrNull { it.id == tool.selectedBone }
    if (bone == null) {
        Hint("Tap a bone to edit it.")
        return
    }
    val a = rig.joints.indexOfFirst { it.id == bone.a } + 1
    val b = rig.joints.indexOfFirst { it.id == bone.b } + 1
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Bone: joint $a – joint $b", fontSize = 13.sp, modifier = Modifier.weight(1f))
        OutlinedButton(
            onClick = { vm.rigDeleteBone() }, modifier = Modifier.height(32.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
        ) {
            Icon(Icons.Filled.ContentCut, null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Cut", fontSize = 11.sp)
        }
    }
    CompactSlider(
        "Stiffness", bone.stiffness, 0f..1f, 0.5f, { v -> vm.rigEditBone { it.copy(stiffness = v) } }, vm::commit,
        valueText = { v -> "%.0f%%".format(v * 100) }, track = Tracks.Plain,
    )
    CompactSlider(
        "Springiness", bone.spring, 0f..1f, 0.5f, { v -> vm.rigEditBone { it.copy(spring = v) } }, vm::commit,
        valueText = { v -> "%.0f%%".format(v * 100) }, track = Tracks.Plain,
    )
    if (limit != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Own angle limit", fontSize = 12.sp, modifier = Modifier.weight(1f))
            Switch(bone.limit != null, { on -> vm.rigEditBone(live = false) { it.copy(limit = if (on) limit else null) } })
        }
        if (bone.limit != null) {
            CompactSlider(
                "Limit", bone.limit, 0.05f..1f, limit, { v -> vm.rigEditBone { it.copy(limit = v) } }, vm::commit,
                valueText = { v -> "%.0f%%".format(v * 100) }, track = Tracks.Plain,
            )
        } else Hint("Uses the effect's limit (%.0f%%).".format(limit * 100))
    }
}

/** Brush direction: filled in its color while picked, outlined otherwise. */
@Composable
private fun PolarityButton(label: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.height(30.dp).clip(RoundedCornerShape(8.dp))
            .background(if (selected) color else color.copy(alpha = 0.12f))
            .border(1.5.dp, color, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 11.sp, color = if (selected) Color.White else color, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
    }
}
