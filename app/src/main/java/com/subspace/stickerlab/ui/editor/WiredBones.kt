package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.BoneStrands
import com.subspace.stickerlab.data.BoneSystem

/** A wire of the bone list from the bone [from] to [to]; [lane] = its track at the left when it goes to another row (-1: straight across). */
internal class BoneWire(val from: String, val to: String, val lane: Int)

/** How the bone list is laid out: [rows] of bones, strand after strand, and the wires between those that are joined. */
internal class BoneRows(strands: BoneStrands, perRow: Int) {
    val rows: List<List<String>> = strands.all.flatMap { it.bones.chunked(perRow) }
    val wires: List<BoneWire> = buildList {
        var branch = 0
        for (s in strands.all) {
            s.from?.let { add(BoneWire(it, s.bones.first(), 1 + branch++ % (LANES - 1))) }
            s.bones.zipWithNext().forEachIndexed { i, (a, b) -> add(BoneWire(a, b, if ((i + 1) % perRow == 0) 0 else -1)) }
        }
    }

    companion object { const val LANES = 4 }
}

private const val PER_ROW = 3
private val ROW = 30.dp
private val GAP = 11.dp
private val LANE = 5.dp

/**
 * The bones of [system], strand after strand, each joined to the next by a wire in its color as nodes are; a strand that branches
 * off is wired to the bone it hangs on. [lit] = the selected ones; [onHold]: a bone was held.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WiredBones(system: BoneSystem, lit: Set<String>, onHold: (String) -> Unit, onTap: (String) -> Unit) {
    val plan = remember(system.bones, system.joints) { BoneRows(system.strands, PER_ROW) }
    val place = remember(plan) { plan.rows.flatMapIndexed { r, row -> row.mapIndexed { c, id -> id to (r to c) } }.toMap() }
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    val inset = LANE * BoneRows.LANES + 4.dp
    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).drawBehind {
            val left = inset.toPx(); val gap = GAP.toPx(); val h = ROW.toPx()
            val w = (size.width - left - gap * (PER_ROW - 1)) / PER_ROW
            fun x(c: Int) = left + c * (w + gap)
            fun y(r: Int) = r * (h + gap)
            for (wire in plan.wires) {
                val (r0, c0) = place[wire.from] ?: continue; val (r1, c1) = place[wire.to] ?: continue
                val end = Offset(x(c1), y(r1) + h / 2)
                val p = Path()
                if (wire.lane < 0) { p.moveTo(x(c0) + w, end.y); p.lineTo(end.x, end.y) }
                else {
                    // down into the gap under its row, over to the wire's own track, down it and across to the other bone
                    val track = left - 4.dp.toPx() - LANE.toPx() * (wire.lane + 0.5f)
                    val low = y(r0) + h + gap * (0.25f + 0.17f * wire.lane)
                    p.moveTo(x(c0) + w * (if (wire.lane == 0) 0.85f else 0.3f + 0.14f * wire.lane), y(r0) + h)
                    p.lineTo(x(c0) + w * (if (wire.lane == 0) 0.85f else 0.3f + 0.14f * wire.lane), low)
                    p.lineTo(track, low); p.lineTo(track, end.y); p.lineTo(end.x, end.y)
                }
                val on = wire.from in lit || wire.to in lit
                drawPath(
                    p, Color(system.colorOf(wire.to)).copy(alpha = if (on || lit.isEmpty()) 1f else 0.6f),
                    style = Stroke((if (on) 2.6f else 1.8f) * density, join = StrokeJoin.Round, pathEffect = PathEffect.cornerPathEffect(4.dp.toPx())),
                )
                drawCircle(Color(system.colorOf(wire.to)), 2.5.dp.toPx(), end)
            }
        }.padding(start = inset),
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        for (row in plan.rows) Row(Modifier.fillMaxWidth().height(ROW), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            for (id in row) {
                val b = system.bone(id) ?: continue
                val sel = id in lit
                Row(
                    Modifier.weight(1f).height(ROW).clip(shape)
                        .background(if (sel) scheme.secondaryContainer else scheme.surfaceVariant)
                        .border(if (sel) 2.dp else 1.dp, if (sel) scheme.primary else Color(system.colorOf(id)).copy(alpha = 0.5f), shape)
                        .combinedClickable(onLongClickLabel = "Pick several", onLongClick = { onHold(id) }) { onTap(id) }.padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(11.dp).clip(CircleShape).background(Color(system.colorOf(id))).border(1.dp, Color.Black.copy(alpha = 0.3f), CircleShape))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        system.nameOf(b), Modifier.weight(1f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (b.name.isEmpty()) scheme.onSurfaceVariant.copy(alpha = 0.8f) else scheme.onSurface,
                    )
                }
            }
            repeat(PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
