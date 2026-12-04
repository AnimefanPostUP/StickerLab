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
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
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
    /** The effect's angle limits are on: offer the Limits tool. */
    limitsOn: Boolean = false,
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
                        RigMode.LIMIT -> "Paint over bones: " + if (tool.more) "more room to swing (wider wedge)." else "less room (narrower wedge)."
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
            // the edit modes: one switch, set apart from the other buttons
            val modes = RigMode.entries.filter { it != RigMode.LIMIT || limitsOn }
            val mode = if (tool.mode == RigMode.LIMIT && !limitsOn) RigMode.MOVE else tool.mode
            Row(
                Modifier.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.secondaryContainer)
                    .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f), RoundedCornerShape(18.dp)).padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                modes.forEach { m ->
                    val sel = mode == m
                    Row(
                        Modifier.height(30.dp).clip(RoundedCornerShape(15.dp))
                            .background(if (sel) MaterialTheme.colorScheme.secondary else Color.Transparent)
                            .clickable { onTool { it.copy(mode = m) } }.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val tint = if (sel) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSecondaryContainer
                        Icon(
                            when (m) {
                                RigMode.MOVE -> Icons.Filled.OpenWith; RigMode.CUT -> Icons.Filled.ContentCut
                                RigMode.BRUSH -> Icons.Filled.Brush; RigMode.LIMIT -> Icons.Filled.Architecture
                            },
                            null, Modifier.size(15.dp), tint = tint,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(m.label, fontSize = 11.sp, color = tint)
                    }
                }
            }
            if (mode == RigMode.BRUSH || mode == RigMode.LIMIT) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (mode == RigMode.BRUSH) {
                        BrushChannel.entries.forEach { c ->
                            FilterChip(tool.channel == c, { onTool { it.copy(channel = c) } }, label = { Text(c.label, fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
                        }
                    }
                    val (moreLabel, lessLabel) = when {
                        mode == RigMode.LIMIT -> "More room" to "Less room"
                        tool.channel == BrushChannel.STIFFNESS -> "Stiff" to "Wobbly"
                        else -> "Springy" to "Calm"
                    }
                    // strengthening = green, weakening = red
                    PolarityButton("+ $moreLabel", tool.more, Color(0xFF2E7D32)) { onTool { it.copy(more = true) } }
                    PolarityButton("− $lessLabel", !tool.more, Color(0xFFC62828)) { onTool { it.copy(more = false) } }
                }
            }
        }
    }
}

/** Brush direction: filled in its color while picked, outlined otherwise. */
@Composable
private fun PolarityButton(label: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.height(28.dp).clip(RoundedCornerShape(8.dp))
            .background(if (selected) color else color.copy(alpha = 0.12f))
            .border(1.5.dp, color, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 11.sp, color = if (selected) Color.White else color, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
    }
}
