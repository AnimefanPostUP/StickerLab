package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.NodeSides

/**
 * A card drawn as a box with, on its top, left and bottom edges, a button each for In, Out and
 * Off ([NodeSides]): what that edge of the card holds. The right edge always has the outputs.
 * [sides]: the current edges (top, left, bottom); [onSet]: an edge set to 'i', 'o' or '-'.
 */
@Composable
internal fun SidePicker(sides: String, onSet: (index: Int, v: Char) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.outlineVariant
    @Composable
    fun choice(i: Int, v: Char, icon: ImageVector, desc: String) {
        val on = sides[i] == v
        // a change that would leave no edge with inputs does nothing: shown faint
        val can = on || NodeSides.set(sides, i, v) != sides
        Box(
            Modifier.size(26.dp).clip(RoundedCornerShape(7.dp))
                .background(if (on) accent else MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable(enabled = can && !on) { onSet(i, v) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, desc, Modifier.size(15.dp), tint = when { on -> MaterialTheme.colorScheme.onPrimary; can -> MaterialTheme.colorScheme.onSurface; else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f) })
        }
    }
    @Composable
    fun three(i: Int, edge: String) {
        // arrows towards the card (inputs) and away from it (outputs)
        val (toward, away) = when (i) {
            NodeSides.I_TOP -> Icons.Filled.ArrowDownward to Icons.Filled.ArrowUpward
            NodeSides.I_LEFT -> Icons.Filled.ArrowForward to Icons.Filled.ArrowBack
            else -> Icons.Filled.ArrowUpward to Icons.Filled.ArrowDownward
        }
        choice(i, 'i', toward, "$edge: inputs")
        choice(i, 'o', away, "$edge: outputs")
        choice(i, '-', Icons.Filled.Block, "$edge: nothing")
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("SOCKETS", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(start = 30.dp, top = 3.dp, bottom = 3.dp)) { three(NodeSides.I_TOP, "Top") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(end = 4.dp)) { three(NodeSides.I_LEFT, "Left") }
            // the card: its edges lit by what they hold
            Box(
                Modifier.size(width = 100.dp, height = 80.dp).clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh).border(1.dp, line, RoundedCornerShape(8.dp)),
            ) {
                fun ink(c: Char) = when (c) { 'i' -> Color(0xFF7B6BE0); 'o' -> Color(0xFF4ADE80); else -> Color.Transparent }
                Box(Modifier.align(Alignment.TopCenter).padding(top = 2.dp).size(width = 74.dp, height = 3.dp).clip(RoundedCornerShape(2.dp)).background(ink(sides[NodeSides.I_TOP])))
                Box(Modifier.align(Alignment.CenterStart).padding(start = 2.dp).size(width = 3.dp, height = 54.dp).clip(RoundedCornerShape(2.dp)).background(ink(sides[NodeSides.I_LEFT])))
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp).size(width = 74.dp, height = 3.dp).clip(RoundedCornerShape(2.dp)).background(ink(sides[NodeSides.I_BOTTOM])))
                Box(Modifier.align(Alignment.CenterEnd).padding(end = 2.dp).size(width = 3.dp, height = 54.dp).clip(RoundedCornerShape(2.dp)).background(ink('o')))
                Text("Out →", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(start = 30.dp, top = 3.dp, bottom = 3.dp)) { three(NodeSides.I_BOTTOM, "Bottom") }
    }
}
