package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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

/**
 * The rig tool's bar over the preview: a joint box to drag new joints out of (each new joint is
 * joined to the selected one by a bone and becomes the selection), a trash to drop joints on (or
 * tap: deletes the selected joint), and the tools: Move (drag joints), Cut (swipe across bones)
 * and Brush (paint bones stiffer / floppier or springier / calmer).
 */
@Composable
fun RigToolbar(
    tool: RigTool,
    trashHot: Boolean,
    onTool: ((RigTool) -> RigTool) -> Unit,
    onDone: () -> Unit,
    onDeleteSelected: () -> Unit,
    /** The joint being dragged out of the box (root coordinates; null = no drag). */
    onJointDrag: (Offset?) -> Unit,
    onJointDrop: (Offset) -> Unit,
    onTrashRect: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val drag by rememberUpdatedState(onJointDrag)
    val drop by rememberUpdatedState(onJointDrop)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
        shadowElevation = 8.dp,
        modifier = modifier.padding(8.dp),
    ) {
        Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // the joint box: drag a joint out of it onto the sticker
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
                    Text("Joint", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                // the trash: drop a joint on it, or tap to delete the selected joint
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (trashHot) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer)
                        .onGloballyPositioned { onTrashRect(it.boundsInRoot()) }
                        .clickable(enabled = tool.selectedJoint != null) { onDeleteSelected() },
                ) {
                    Icon(Icons.Filled.Delete, "Delete joint", Modifier.size(20.dp), tint = if (trashHot) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer)
                    Text("Trash", fontSize = 10.sp, color = if (trashHot) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer)
                }
                Text(
                    when (tool.mode) {
                        RigMode.MOVE -> "Drag a joint from the box onto the sticker: it joins the selected joint. Drag joints to move them, onto the trash to delete."
                        RigMode.CUT -> "Swipe across bones to cut them."
                        RigMode.BRUSH -> "Paint over bones: " + if (tool.channel == BrushChannel.STIFFNESS) {
                            if (tool.more) "stiffer (thick lines)." else "floppier (thin, dotted)."
                        } else {
                            if (tool.more) "springier (wavier)." else "calmer (straighter)."
                        }
                    },
                    fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDone) { Icon(Icons.Filled.Check, "Done") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                RigMode.entries.forEach { m ->
                    FilterChip(
                        tool.mode == m, { onTool { it.copy(mode = m) } },
                        label = { Text(m.label, fontSize = 11.sp) },
                        leadingIcon = {
                            Icon(
                                when (m) { RigMode.MOVE -> Icons.Filled.OpenWith; RigMode.CUT -> Icons.Filled.ContentCut; RigMode.BRUSH -> Icons.Filled.Brush },
                                null, Modifier.size(14.dp),
                            )
                        },
                        modifier = Modifier.height(28.dp),
                    )
                }
            }
            if (tool.mode == RigMode.BRUSH) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    BrushChannel.entries.forEach { c ->
                        FilterChip(tool.channel == c, { onTool { it.copy(channel = c) } }, label = { Text(c.label, fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
                    }
                    val (moreLabel, lessLabel) = if (tool.channel == BrushChannel.STIFFNESS) "Stiff" to "Wobbly" else "Springy" to "Calm"
                    FilterChip(tool.more, { onTool { it.copy(more = true) } }, label = { Text("+ $moreLabel", fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
                    FilterChip(!tool.more, { onTool { it.copy(more = false) } }, label = { Text("− $lessLabel", fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
                }
            }
        }
    }
}
