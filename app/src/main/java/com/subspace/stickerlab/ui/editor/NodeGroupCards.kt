package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Output
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.ST
import com.subspace.stickerlab.data.VisualMod

/** A group card's header color (the packing system's own). */
internal val GROUP_COLOR = Color(0xFF7A4FD0)

/**
 * A group (packed nodes) as one card: its name, its outputs and its inputs, like a node. An
 * input nothing feeds shows the value of the input inside it stands for (change it here or
 * inside). Double tap the header or the open button to go inside.
 */
@Composable
internal fun GroupCard(
    gl: GroupLayout,
    v: ScopeView,
    ed: NodeEd,
    m: VisualMod,
    screen: () -> Offset,
    zoom: () -> Float,
    selected: Boolean,
    picked: Boolean,
    error: Boolean,
    onSelect: () -> Unit,
    onMove: (Offset) -> Unit,
    onMoveEnd: () -> Unit,
    onOpen: () -> Unit,
    onWireStart: (port: String, input: Boolean) -> Unit,
    onWireMove: (Offset) -> Unit,
    onWireEnd: () -> Unit,
    onOutTap: (port: String) -> Unit,
    actions: () -> List<NodeAction>,
) {
    val gr = gl.gr
    val density = LocalDensity.current.density
    val pad = 12f
    val move by rememberUpdatedState(onMove)
    val moveEnd by rememberUpdatedState(onMoveEnd)
    val select by rememberUpdatedState(onSelect)
    val open by rememberUpdatedState(onOpen)
    val shape = nodeCorners(8f)
    Box(Modifier.cardAt(screen, zoom, density, pad, gl.w)) {
        Column(
            Modifier.padding(horizontal = pad.dp).width(gl.w.dp)
                .shadow(if (selected) 8.dp else 4.dp, shape).clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    if (selected || error) 2.dp else 1.dp,
                    when { error -> Color(0xFFE5484D); selected -> MaterialTheme.colorScheme.primary; else -> GROUP_COLOR.copy(alpha = 0.7f) },
                    shape,
                )
                .picked(picked, shape)
                .pointerInput(gr.id) { detectTapGestures(onTap = { select() }) },
        ) {
            Row(
                Modifier.fillMaxWidth().height(NodeLayout.HEAD.dp).background(headerBrush(GROUP_COLOR, false))
                    .pointerInput(gr.id, "open") { detectTapGestures(onTap = { select() }, onDoubleTap = { open() }) }
                    .headerDrag(gr.id, density, {}, { move(it) }, { moveEnd() })
                    .padding(start = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Inventory2, null, Modifier.size(15.dp), tint = Color(0xFFCDB8FF))
                Spacer(Modifier.width(4.dp))
                Text(
                    gr.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = headShadow), modifier = Modifier.weight(1f),
                )
                if (picked) Icon(Icons.Filled.CheckCircle, "Selected", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                else {
                    Icon(Icons.Filled.OpenInFull, "Open the group", Modifier.size(18.dp).clip(CircleShape).clickable { open() }.padding(2.dp), tint = Color.White)
                    Text(
                        if (gr.collapsed) "▸" else "▾", fontSize = 11.sp, color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.clickable { ed.setGraph(false) { g -> g.copy(groups = g.groups.map { if (it.id == gr.id) it.copy(collapsed = !it.collapsed) else it }) } }.padding(horizontal = 4.dp),
                    )
                    CardMenu(actions, title = gl.gr.name)
                }
            }
            if (!gr.collapsed) {
                for (o in gl.outs) Row(Modifier.fillMaxWidth().height(NodeLayout.ROW.dp).padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    Text(o.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val exposed = ed.graph().exposed
                for (p in gl.ins) {
                    val fed = v.feed(gr.id, p.port) != null
                    val n = p.node
                    if (fed || n == null) Row(Modifier.fillMaxWidth().height(NodeLayout.ROW.dp).padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else InputRow(n, p.sock, ed, m, false, exposed, p.label)
                }
                Spacer(Modifier.height(NodeLayout.FOOT.dp))
            }
        }
        val g = ed.graph()
        for (o in gl.outs) gl.outPos(o.port.key)?.let { pt ->
            val r = o.port.targets.firstOrNull()
            val shown = g.view.let { gv -> r != null && gv != null && g.linkInto(gv, "in")?.let { it.from == r.node && it.out == r.key } == true }
            SocketDot(pt.x - gl.x + pad, pt.y - gl.y, o.sock.type, shown, gr.id to o.port.key, { onWireStart(o.port.key, false) }, onWireMove, onWireEnd, onTap = { if (selected || picked) onOutTap(o.port.key) else select() })
        }
        for (i in gl.ins) gl.inPos(i.port.key)?.let { pt ->
            SocketDot(pt.x - gl.x + pad, pt.y - gl.y, i.sock.type, false, gr.id to "in:" + i.port.key, { onWireStart(i.port.key, true) }, onWireMove, onWireEnd)
        }
    }
}

/**
 * Inside a group: its Group input (what comes in, as outputs on the right) or Group output card
 * (what goes out, as inputs on the left), each with a "+" row: drag a wire to it for a new port.
 * [removable]: ports nothing outside uses, which "×" takes away.
 */
@Composable
internal fun PortCard(
    pl: PortCardLayout,
    screen: () -> Offset,
    zoom: () -> Float,
    onMove: (Offset) -> Unit,
    onMoveEnd: () -> Unit,
    onWireStart: (port: String) -> Unit,
    onWireMove: (Offset) -> Unit,
    onWireEnd: () -> Unit,
    removable: (String) -> Boolean,
    onRemove: (String) -> Unit,
) {
    val density = LocalDensity.current.density
    val pad = 12f
    val move by rememberUpdatedState(onMove)
    val moveEnd by rememberUpdatedState(onMoveEnd)
    val shape = nodeCorners(8f)
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.cardAt(screen, zoom, density, pad, pl.w)) {
        Column(
            Modifier.padding(horizontal = pad.dp).width(pl.w.dp).shadow(3.dp, shape).clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, GROUP_COLOR.copy(alpha = 0.55f), shape),
        ) {
            Row(
                Modifier.fillMaxWidth().height(NodeLayout.HEAD.dp).background(headerBrush(Color(0xFF4A3A70), false))
                    .headerDrag(if (pl.input) SCOPE_IN else SCOPE_OUT, density, {}, { move(it) }, { moveEnd() })
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (pl.input) Icons.Filled.Input else Icons.Filled.Output, null, Modifier.size(15.dp), tint = Color(0xFFCDB8FF))
                Spacer(Modifier.width(4.dp))
                Text(if (pl.input) "Group input" else "Group output", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
            }
            for (p in pl.ports) Row(
                Modifier.fillMaxWidth().height(NodeLayout.ROW.dp).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (pl.input && removable(p.port.key)) Icon(Icons.Filled.Close, "Remove", Modifier.size(14.dp).clip(CircleShape).clickable { onRemove(p.port.key) }, tint = dim)
                if (pl.input) Spacer(Modifier.weight(1f))
                Text(p.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = if (pl.input) Modifier else Modifier.weight(1f))
                if (!pl.input && removable(p.port.key)) Icon(Icons.Filled.Close, "Remove", Modifier.size(14.dp).clip(CircleShape).clickable { onRemove(p.port.key) }, tint = dim)
            }
            Row(Modifier.fillMaxWidth().height(NodeLayout.ROW.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (pl.input) Spacer(Modifier.weight(1f))
                Text("+ drag a wire here", fontSize = 10.sp, color = dim, maxLines = 1)
            }
            Spacer(Modifier.height(NodeLayout.FOOT.dp))
        }
        for (p in pl.ports) pl.pos(p.port.key)?.let { pt ->
            SocketDot(pt.x - pl.x + pad, pt.y - pl.y, p.sock.type, false, (if (pl.input) SCOPE_IN else SCOPE_OUT) to p.port.key, { onWireStart(p.port.key) }, onWireMove, onWireEnd)
        }
        pl.pos(NEW_PORT)?.let { pt ->
            SocketDot(pt.x - pl.x + pad, pt.y - pl.y, ST.ANY, false, (if (pl.input) SCOPE_IN else SCOPE_OUT) to NEW_PORT, { onWireStart(NEW_PORT) }, onWireMove, onWireEnd)
        }
    }
}
