package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.subspace.stickerlab.anim.Implicit
import com.subspace.stickerlab.anim.NodeDef
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.Prop
import com.subspace.stickerlab.anim.ST
import com.subspace.stickerlab.anim.Sock
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.Gradients
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.VisualMod
import com.subspace.stickerlab.ui.common.LocalPropHost
import com.subspace.stickerlab.ui.common.NumberEntryDialog
import com.subspace.stickerlab.ui.common.SliderKind
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.draw.drawWithContent
import com.subspace.stickerlab.ui.common.SliderTrack
import com.subspace.stickerlab.ui.common.Tracks
import com.subspace.stickerlab.ui.common.sliderKindOf
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.roundToInt

/**
 * Where everything of a node card is, in canvas dp: rows of fixed heights (header, settings, the
 * extra row of the color ramp / picture, outputs, inputs), so the editor knows where every socket
 * is without measuring.
 */
internal class NodeLayout(val n: GNode, val def: NodeDef?, val props: List<Prop>, val extra: Boolean, val outs: List<Sock>, val ins: List<Sock>) {
    /** A junction (Reroute: a dot) or a Jump (a one-row pill): its sockets at its middle height. */
    val pill = n.type == NodeLib.REROUTE || n.type == NodeGraph.JUMP_IN || n.type == NodeGraph.JUMP_OUT
    val w = when (n.type) { NodeLib.REROUTE -> DOT; NodeGraph.JUMP_IN, NodeGraph.JUMP_OUT -> JUMP_W; NodeLib.VIEWER -> 112f; else -> 176f }
    val top = HEAD + props.size * PROP + if (extra) PROP else 0f
    val h = when {
        n.type == NodeLib.REROUTE -> DOT
        pill -> PILL
        n.collapsed -> HEAD
        else -> top + (outs.size + ins.size) * ROW + FOOT
    }

    fun outPos(key: String): Offset? {
        if (pill) return if (outs.any { it.key == key }) Offset(n.x + w, n.y + h / 2) else null
        if (n.collapsed) return if (outs.any { it.key == key }) Offset(n.x + w, n.y + HEAD / 2) else null
        val i = outs.indexOfFirst { it.key == key }.takeIf { it >= 0 } ?: return null
        return Offset(n.x + w, n.y + top + i * ROW + ROW / 2)
    }

    fun inPos(key: String): Offset? {
        if (pill) return if (ins.any { it.key == key }) Offset(n.x, n.y + h / 2) else null
        if (n.collapsed) return if (ins.any { it.key == key }) Offset(n.x, n.y + HEAD / 2) else null
        val i = ins.indexOfFirst { it.key == key }.takeIf { it >= 0 } ?: return null
        return Offset(n.x, n.y + top + (outs.size + i) * ROW + ROW / 2)
    }

    companion object {
        const val HEAD = 28f
        const val ROW = 24f
        const val PROP = 28f
        const val FOOT = 6f
        /** A junction dot's size. */
        const val DOT = 18f
        /** A Jump's height and width. */
        const val PILL = 24f
        const val JUMP_W = 104f

        fun of(n: GNode, prop: (String, String) -> Int): NodeLayout {
            val def = NodeLib.def(n.type) ?: return NodeLayout(n, null, emptyList(), false, emptyList(), emptyList())
            val props = def.props.filter { !(def.id == NodeLib.COLOR_RAMP && it.key == "n") }
            val extra = def.id == NodeLib.COLOR_RAMP || def.id == NodeLib.PICTURE
            return NodeLayout(n, def, props, extra, def.outs, def.visibleInputs { k -> prop(n.id, k) })
        }
    }
}

/** An entry of a card's "…" menu (and the toolbar's actions window). */
internal class NodeAction(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val tint: Color? = null, val on: Boolean = false, val enabled: Boolean = true, val run: () -> Unit)

/** A card's "…" button and its menu of [actions]. */
@Composable
internal fun CardMenu(actions: () -> List<NodeAction>, tint: Color = Color.White, size: Int = 20) {
    var open by remember { mutableStateOf(false) }
    Box {
        androidx.compose.material3.Icon(
            Icons.Filled.MoreHoriz, "Node options",
            Modifier.size(size.dp).clip(CircleShape).clickable { open = true }.padding(2.dp), tint = tint.copy(alpha = 0.9f),
        )
        if (open) ActionsMenu(actions(), onDismiss = { open = false })
    }
}

/** [actions] as a menu (the Effects' hover windows look). */
@Composable
internal fun ActionsMenu(actions: List<NodeAction>, onDismiss: () -> Unit, header: (@Composable () -> Unit)? = null, footer: (@Composable () -> Unit)? = null) {
    DropdownMenu(true, onDismiss, modifier = Modifier.width(248.dp)) {
        header?.invoke()
        for (a in actions) DropdownMenuItem(
            text = { Text(a.label, fontSize = 12.sp, fontWeight = FontWeight.Medium) },
            leadingIcon = { androidx.compose.material3.Icon(a.icon, null, Modifier.size(16.dp), tint = a.tint ?: MaterialTheme.colorScheme.onSurfaceVariant) },
            trailingIcon = if (a.on) ({ Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)) }) else null,
            enabled = a.enabled,
            onClick = { onDismiss(); a.run() },
            modifier = Modifier.height(36.dp),
        )
        footer?.invoke()
    }
}

/** The header's look: from the card's surface into the category color. */
@Composable
internal fun headerBrush(cat: Color, muted: Boolean): Brush = if (muted) Brush.horizontalGradient(listOf(Color(0xFF3A3A3A), Color.Gray)) else Brush.horizontalGradient(
    0f to MaterialTheme.colorScheme.surfaceContainer, 0.28f to MaterialTheme.colorScheme.surfaceContainerHigh, 1f to cat,
)

internal val headShadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.4f), Offset(0f, 1f), 2f)

/**
 * A socket: a dot of its type's color, a finger wide, at [lx], [ly] (card dp, its middle). Drag
 * starts a wire; [onTap] (outputs): preview it; [ring]: the output being previewed.
 */
@Composable
internal fun SocketDot(lx: Float, ly: Float, type: ST, ring: Boolean, keys: Any, onStart: () -> Unit, onMove: (Offset) -> Unit, onEnd: () -> Unit, onTap: (() -> Unit)? = null) {
    val density = LocalDensity.current.density
    val start by rememberUpdatedState(onStart)
    val mv by rememberUpdatedState(onMove)
    val end by rememberUpdatedState(onEnd)
    val tap by rememberUpdatedState(onTap)
    Box(
        Modifier.offset((lx - 12f).dp, (ly - 12f).dp).size(24.dp).pointerInput(keys) {
            detectDragGestures(onDragStart = { start() }, onDragEnd = { end() }, onDragCancel = { end() }) { ch, d ->
                ch.consume(); mv(Offset(d.x / density, d.y / density))
            }
        }.then(if (onTap == null) Modifier else Modifier.pointerInput(keys, "tap") { detectTapGestures(onTap = { tap?.invoke() }) }),
        contentAlignment = Alignment.Center,
    ) {
        if (ring) Box(Modifier.size(17.dp).border(2.dp, Color.White, CircleShape))
        Box(Modifier.size(11.dp).clip(CircleShape).background(typeColor(type)).border(1.dp, Color.Black.copy(alpha = 0.55f), CircleShape))
    }
}

/** A card's place on the screen: at [screen] (px), drawn [zoom] times its size, [pad] dp of room around it for its sockets. */
internal fun Modifier.cardAt(screen: Offset, zoom: Float, density: Float, pad: Float, w: Float): Modifier = this
    .offset { IntOffset((screen.x - pad * density * zoom).roundToInt(), screen.y.roundToInt()) }
    .graphicsLayer { scaleX = zoom; scaleY = zoom; transformOrigin = TransformOrigin(0f, 0f) }
    .width((w + 2 * pad).dp)

/** Drag on the header: moves the card (and every card selected with it). */
internal fun Modifier.headerDrag(key: Any, density: Float, onStart: () -> Unit, onMove: (Offset) -> Unit, onEnd: () -> Unit): Modifier = pointerInput(key) {
    detectDragGestures(onDragStart = { onStart() }, onDragEnd = { onEnd() }, onDragCancel = { onEnd() }) { ch, d ->
        ch.consume(); onMove(Offset(d.x / density, d.y / density))
    }
}

/** The accent wash and outline over a card picked in the selection mode. */
@Composable
internal fun Modifier.picked(on: Boolean, shape: androidx.compose.ui.graphics.Shape): Modifier {
    if (!on) return this
    val a = MaterialTheme.colorScheme.primary
    return this.drawWithContent { drawContent(); drawRect(a.copy(alpha = 0.14f)) }.border(2.dp, a, shape)
}

/**
 * One node: header (drag to move, tap to select, "…" for its actions), settings, outputs, inputs
 * with their values, sockets. [picked]: chosen in the selection mode (a check instead of the menu).
 */
@Composable
internal fun NodeCard(
    lay: NodeLayout,
    ed: NodeEd,
    m: VisualMod,
    screen: Offset,
    zoom: Float,
    selected: Boolean,
    error: String?,
    linked: Set<String>,
    onSelect: () -> Unit,
    onMove: (Offset) -> Unit,
    onMoveEnd: () -> Unit,
    onWireStart: (key: String, input: Boolean) -> Unit,
    onWireMove: (Offset) -> Unit,
    onWireEnd: () -> Unit,
    onRamp: () -> Unit,
    /** Tapped output socket [key] (shown in the Preview node). */
    onOutTap: (key: String) -> Unit = {},
    picked: Boolean = false,
    actions: () -> List<NodeAction> = { emptyList() },
) {
    val n = lay.n
    val def = lay.def
    val density = LocalDensity.current.density
    val pad = 12f // room for the sockets over the card's edges
    val move by rememberUpdatedState(onMove)
    val moveEnd by rememberUpdatedState(onMoveEnd)
    val select by rememberUpdatedState(onSelect)
    val cat = def?.cat?.color?.let { Color(it) } ?: Color(0xFF8A2020)
    if (lay.pill) { PillCard(lay, ed, screen, zoom, selected || picked, onSelect, onMove, onMoveEnd, onWireStart, onWireMove, onWireEnd); return }
    val shape = RoundedCornerShape(8.dp)
    Box(Modifier.cardAt(screen, zoom, density, pad, lay.w)) {
        Column(
            Modifier.padding(horizontal = pad.dp).width(lay.w.dp)
                .shadow(if (selected) 8.dp else 3.dp, shape).clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    if (selected || error != null) 2.dp else 1.dp,
                    when { error != null -> Color(0xFFE5484D); selected -> MaterialTheme.colorScheme.primary; else -> MaterialTheme.colorScheme.outlineVariant },
                    shape,
                )
                .picked(picked, shape)
                .pointerInput(n.id) { detectTapGestures(onTap = { select() }) },
        ) {
            // only the header moves the node (the rest is for its values)
            Row(
                Modifier.fillMaxWidth().height(NodeLayout.HEAD.dp).background(headerBrush(cat, n.muted))
                    .headerDrag(n.id, density, {}, { move(it) }, { moveEnd() })
                    .padding(start = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (def != null) androidx.compose.material3.Icon(nodeLook(def).icon, null, Modifier.size(15.dp), tint = if (n.muted) Color.White else catLight(def.cat))
                Spacer(Modifier.width(4.dp))
                Text(
                    def?.label ?: n.type, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = headShadow),
                    textDecoration = if (n.muted) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f),
                )
                if (n.type == NodeLib.VIEWER) {
                    // the Preview node's eye: its preview on / off
                    val on = ed.graph().view == n.id
                    androidx.compose.material3.Icon(
                        if (on) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        if (on) "Preview on" else "Preview off",
                        Modifier.size(16.dp).clip(CircleShape).clickable { ed.setGraph(false) { g -> g.copy(view = if (g.view == n.id) null else n.id) } },
                        tint = if (on) Color.White else Color.White.copy(alpha = 0.55f),
                    )
                } else if (ed.graph().view == n.id) androidx.compose.material3.Icon(Icons.Filled.Visibility, "Previewed", Modifier.size(15.dp), tint = Color.White)
                if (picked) androidx.compose.material3.Icon(Icons.Filled.CheckCircle, "Selected", Modifier.padding(start = 2.dp).size(16.dp), tint = MaterialTheme.colorScheme.primary)
                else {
                    if (n.type != NodeLib.VIEWER) Text(
                        if (n.collapsed) "▸" else "▾", fontSize = 11.sp, color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.clickable { ed.setGraph(false) { g -> g.copy(nodes = g.nodes.map { if (it.id == n.id) it.copy(collapsed = !it.collapsed) else it }) } }.padding(horizontal = 4.dp),
                    )
                    CardMenu(actions, size = if (n.type == NodeLib.VIEWER) 16 else 20)
                }
            }
            if (!n.collapsed && def != null) {
                for (p in lay.props) PropRow(n, p, ed)
                if (def.id == NodeLib.COLOR_RAMP) RampBar(n.id, m, Modifier.padding(horizontal = 8.dp, vertical = 5.dp).fillMaxWidth().height((NodeLayout.PROP - 10).dp).clickable { onRamp() })
                if (def.id == NodeLib.PICTURE) PictureRow(n, ed)
                for (o in lay.outs) {
                    Row(Modifier.fillMaxWidth().height(NodeLayout.ROW.dp).padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.weight(1f))
                        Text(def.outLabel?.invoke(o.key) { k -> ed.prop(n.id, k) } ?: o.label, fontSize = 11.sp, maxLines = 1)
                    }
                }
                val exposed = ed.graph().exposed
                for (s in lay.ins) InputRow(n, s, ed, m, s.key in linked, exposed)
                Spacer(Modifier.height(NodeLayout.FOOT.dp))
            }
        }
        if (!n.collapsed) {
            val g = ed.graph()
            for (o in lay.outs) {
                val p = lay.outPos(o.key) ?: continue
                val shown = g.view != null && g.node(g.view)?.type == NodeLib.VIEWER && g.linkInto(g.view, "in")?.let { it.from == n.id && it.out == o.key } == true
                SocketDot(p.x - n.x + pad, p.y - n.y, o.type, shown, n.id to o.key, { onWireStart(o.key, false) }, onWireMove, onWireEnd, onTap = { onOutTap(o.key) })
            }
            for (i in lay.ins) {
                val p = lay.inPos(i.key) ?: continue
                SocketDot(p.x - n.x + pad, p.y - n.y, i.type, false, n.id to "in:" + i.key, { onWireStart(i.key, true) }, onWireMove, onWireEnd)
            }
        }
    }
    if (error != null && selected) {
        // the error under the selected card
        Text(
            error, fontSize = 10.sp, color = Color(0xFFE5484D), maxLines = 3,
            modifier = Modifier.offset { IntOffset(screen.x.roundToInt(), (screen.y + (lay.h + 4f) * density * zoom).roundToInt()) }.width((lay.w * zoom).dp),
        )
    }
}

/**
 * A junction (Reroute: a dot where a wire splits) or a Jump (a pill with its name: a wire without
 * the wire). Drag it to move it; its sockets sit just outside it.
 */
@Composable
private fun PillCard(
    lay: NodeLayout, ed: NodeEd, screen: Offset, zoom: Float, selected: Boolean,
    onSelect: () -> Unit, onMove: (Offset) -> Unit, onMoveEnd: () -> Unit,
    onWireStart: (key: String, input: Boolean) -> Unit, onWireMove: (Offset) -> Unit, onWireEnd: () -> Unit,
) {
    val n = lay.n
    val density = LocalDensity.current.density
    val pad = 14f
    val move by rememberUpdatedState(onMove)
    val moveEnd by rememberUpdatedState(onMoveEnd)
    val select by rememberUpdatedState(onSelect)
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.cardAt(screen, zoom, density, pad, lay.w).height(lay.h.dp)) {
        val body = Modifier.padding(start = pad.dp).width(lay.w.dp).height(lay.h.dp)
            .pointerInput(n.id) { detectTapGestures(onTap = { select() }) }
            .headerDrag(n.id to "move", density, {}, { move(it) }, { moveEnd() })
        if (n.type == NodeLib.REROUTE) {
            Box(
                body.shadow(3.dp, CircleShape).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .border(2.dp, if (selected) Color.White else accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White)) }
        } else {
            val input = n.type == NodeGraph.JUMP_IN
            val shape = RoundedCornerShape(12.dp)
            val yellow = Color(0xFFFACC15)
            Row(
                body.shadow(3.dp, shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(if (selected) 2.dp else 1.dp, if (selected) accent else yellow.copy(alpha = 0.6f), shape).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (!input) JumpName(n, ed, yellow)
                androidx.compose.material3.Icon(Icons.Filled.Bolt, null, Modifier.size(13.dp), tint = yellow)
                Text(if (input) "Jump in" else "Jump out", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
                if (input) JumpName(n, ed, yellow)
            }
        }
        val g = ed.graph()
        val dot = n.type == NodeLib.REROUTE
        for (o in lay.outs) lay.outPos(o.key)?.let { p ->
            SocketDot(p.x - n.x + pad + (if (dot) 5f else 0f), p.y - n.y, com.subspace.stickerlab.anim.NodeCompiler.outType(g, n.id, o.key), false, n.id to o.key, { onWireStart(o.key, false) }, onWireMove, onWireEnd)
        }
        for (i in lay.ins) lay.inPos(i.key)?.let { p ->
            SocketDot(p.x - n.x + pad - (if (dot) 5f else 0f), p.y - n.y, ST.ANY, false, n.id to "in:" + i.key, { onWireStart(i.key, true) }, onWireMove, onWireEnd)
        }
    }
}

/** A Jump's name chip: a Jump out picks which Jump in it gives (the names of the graph's Jump ins). */
@Composable
private fun JumpName(n: GNode, ed: NodeEd, tint: Color) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            n.ref.ifBlank { "?" }, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = tint,
            modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(tint.copy(alpha = 0.15f))
                .clickable(enabled = n.type == NodeGraph.JUMP_OUT) { open = true }.padding(horizontal = 4.dp, vertical = 1.dp),
        )
        if (open) DropdownMenu(true, { open = false }) {
            val names = ed.graph().nodes.filter { it.type == NodeGraph.JUMP_IN }.map { it.ref }.distinct()
            if (names.isEmpty()) Text("No Jump in yet", fontSize = 12.sp, modifier = Modifier.padding(12.dp))
            for (nm in names) DropdownMenuItem(
                text = { Text(nm, fontSize = 13.sp, fontWeight = if (nm == n.ref) FontWeight.SemiBold else FontWeight.Normal) },
                onClick = { open = false; ed.setGraph(false) { g -> g.copy(nodes = g.nodes.map { if (it.id == n.id) it.copy(ref = nm) else it }) } },
                modifier = Modifier.height(34.dp),
            )
        }
    }
}

private fun fmt(v: Float, step: Float): String = when {
    step >= 1f -> "%.0f".format(v)
    step >= 0.1f -> "%.1f".format(v)
    step >= 0.01f -> "%.2f".format(v)
    else -> "%.3f".format(v)
}

/** An input's row: its name and, unlinked, its own value. */
@Composable
internal fun InputRow(n: GNode, s0: Sock, ed: NodeEd, m: VisualMod, linked: Boolean, exposed: List<String>, label: String? = null) {
    val s = if (label == null) s0 else Sock(s0.key, label, s0.type, s0.def, s0.defColor, s0.min, s0.max, s0.step, s0.implicit, s0.uniformOnly, s0.hidden)
    val key = NodeGraph.key(n.id, s.key)
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val shown = !linked && exposed.any { it == key || it == "$key.x" || it == "$key.y" }
    val pin = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().height(NodeLayout.ROW.dp)
            // a dot: this value also shows in the Effects tab
            .drawBehind { if (shown) drawCircle(pin, 2.5.dp.toPx(), Offset(5.5.dp.toPx(), size.height / 2)) }
            .padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when {
            linked || s.type == ST.ANY -> Text(s.label, fontSize = 11.sp, maxLines = 1)
            s.type == ST.IMAGE -> Text("${s.label} · element", fontSize = 11.sp, color = dim, maxLines = 1)
            s.type == ST.FLOAT -> NumField(s.label, m.params[key] ?: s.def[0], s.def[0], s.step, s.min, s.max, key, ed, m, Modifier.weight(1f), nodeTrack(s.key, s.label))
            s.type == ST.VECTOR -> when (s.implicit) {
                Implicit.UV -> Text("${s.label} · UV", fontSize = 11.sp, color = dim, maxLines = 1)
                Implicit.OBJECT -> Text("${s.label} · Object", fontSize = 11.sp, color = dim, maxLines = 1)
                else -> {
                    Text(s.label, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(44.dp))
                    NumField("x", m.params["$key.x"] ?: s.def[0], s.def[0], 0.01f, -1e4f, 1e4f, "$key.x", ed, m, Modifier.weight(1f), Tracks.Plain, SliderKind.TRANSFORM)
                    NumField("y", m.params["$key.y"] ?: s.def[1], s.def[1], 0.01f, -1e4f, 1e4f, "$key.y", ed, m, Modifier.weight(1f), Tracks.Plain, SliderKind.TRANSFORM)
                }
            }
            s.type == ST.COLOR -> if (s.implicit == Implicit.ELEMENT_COLOR) Text("${s.label} · element", fontSize = 11.sp, color = dim, maxLines = 1) else {
                Text(s.label, fontSize = 11.sp, maxLines = 1, modifier = Modifier.weight(1f))
                val c = m.colors[key] ?: s.defColor
                val host = LocalPropHost.current
                Swatch(
                    c,
                    onLongClick = host?.let { h -> { if (key !in ed.mod().colors) ed.setColor(key, c, false); h.open(Props.modColor(ed.elId, m.id, key)) } },
                ) {
                    if (key !in ed.mod().colors) ed.setColor(key, c, false)
                    ed.onColor("${NodeLib.def(n.type)?.label ?: ""}: ${s.label}", Props.modColor(ed.elId, m.id, key), PATTERN_COLORS)
                }
            }
        }
    }
}

/** A color to pick (tap) or to animate, link and show in the Effects tab ([onLongClick]: the property popup). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Swatch(c: Int, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Box(
        Modifier.size(width = 34.dp, height = 16.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF9E9E9E)).background(Color(c))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    )
}

/**
 * A number drawn as the Effects tab's sliders are: the track shows what it drives ([track], e.g. a
 * hue gradient for a hue) and is tinted by its kind ([SliderKind]); a bounded value fills from
 * its neutral point to the value. Drag sideways to scrub (finer when zoomed in), double tap to
 * reset to [def], hold to type a number; tap the value on the right for the property popup
 * (animate, link, input field, show in the Effects tab), as on the Effects sliders. Its value is
 * effect value [key].
 */
@Composable
private fun NumField(
    label: String, value: Float, def: Float, step: Float, min: Float, max: Float, key: String, ed: NodeEd, m: VisualMod,
    modifier: Modifier = Modifier, track: SliderTrack = Tracks.Plain, kind: SliderKind? = null,
) {
    var typing by remember { mutableStateOf(false) }
    var valueW by remember { mutableIntStateOf(0) }
    val host = LocalPropHost.current
    val density = LocalDensity.current.density
    val cur by rememberUpdatedState(value)
    val path = Props.modParam(ed.elId, m.id, key)
    val linkedHere = host?.linked(path) == true || host?.driven(path) == true
    val sk = kind ?: remember(label) { sliderKindOf(label) }
    val primary = MaterialTheme.colorScheme.primary
    val accent = sk.tint?.let { lerp(primary, it, sk.mix) } ?: primary
    val dimColor = MaterialTheme.colorScheme.surface
    val outline = MaterialTheme.colorScheme.outline
    val border = sk.tint?.let { lerp(MaterialTheme.colorScheme.outlineVariant, it, 0.35f) } ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val bounded = max - min <= 1000f && max > min
    val frac = if (bounded) ((value - min) / (max - min)).coerceIn(0f, 1f) else -1f
    val zeroT = if (bounded && min < 0f && max > 0f) -min / (max - min) else 0f
    val changed = value != def
    val shape = RoundedCornerShape(4.dp)
    // the value stays readable on any track: a halo in the surface color
    val halo = androidx.compose.material3.LocalTextStyle.current.copy(shadow = androidx.compose.ui.graphics.Shadow(dimColor, Offset.Zero, 4f))
    Box(
        modifier.height(19.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(if (sk.tint != null) Modifier.background(sk.tint.copy(alpha = sk.bg)) else Modifier)
            .drawBehind {
                if (frac >= 0f) {
                    track.paint(this, size, frac, zeroT, accent)
                    if (track.dim) {
                        val a = minOf(frac, zeroT) * size.width; val b = maxOf(frac, zeroT) * size.width
                        drawRect(dimColor.copy(alpha = 0.55f), size = androidx.compose.ui.geometry.Size(a, size.height))
                        drawRect(dimColor.copy(alpha = 0.55f), Offset(b, 0f), androidx.compose.ui.geometry.Size(size.width - b, size.height))
                    }
                    if (zeroT > 0f) drawLine(outline.copy(alpha = 0.7f), Offset(zeroT * size.width, size.height - 3.dp.toPx()), Offset(zeroT * size.width, size.height), 1.dp.toPx())
                    // the handle: a slim bar, as on the Effects sliders
                    val x = (frac * size.width).coerceIn(1.5.dp.toPx(), size.width - 1.5.dp.toPx())
                    drawLine(Color.Black.copy(alpha = 0.5f), Offset(x, 0f), Offset(x, size.height), 3.5.dp.toPx())
                    drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx())
                } else {
                    // no range to fill: the track faintly, as a hint of what the value does
                    drawIntoCanvas { c ->
                        c.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), androidx.compose.ui.graphics.Paint().apply { alpha = 0.3f })
                        track.paint(this, size, 0f, 0f, accent)
                        c.restore()
                    }
                }
            }
            .border(1.dp, border, shape)
            .pointerInput(key, step, min, max) {
                var v = 0f
                detectHorizontalDragGestures(onDragStart = { v = cur }, onDragEnd = { ed.commit() }, onDragCancel = { ed.commit() }) { ch, dx ->
                    ch.consume()
                    v = (v + dx / density * step * 0.5f).coerceIn(min, max)
                    ed.setParam(key, (v / step).roundToInt() * step, true)
                }
            }
            .pointerInput(key, def, min, max) {
                detectTapGestures(
                    // the value (right): the property popup, as on the Effects sliders (no popup here: type one)
                    onTap = { p ->
                        if (p.x >= size.width - valueW - 10.dp.toPx()) {
                            if (host == null) typing = true else {
                                if (key !in ed.mod().params) ed.setParam(key, cur, false)
                                host.open(path)
                            }
                        }
                    },
                    onDoubleTap = { ed.setParam(key, def.coerceIn(min, max), false) },
                    // held: type a number straight away
                    onLongPress = { typing = true },
                )
            }
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = halo, modifier = Modifier.weight(1f))
            Text(
                fmt(value, step) + if (linkedHere) " ∿" else "", fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1, style = halo,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                color = when { linkedHere -> MaterialTheme.colorScheme.tertiary; changed -> primary; else -> MaterialTheme.colorScheme.onSurface },
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.onSizeChanged { valueW = it.width }.padding(start = 4.dp),
            )
        }
    }
    if (typing) NumberEntryDialog(label, value) { v -> typing = false; if (v != null) { ed.setParam(key, v.coerceIn(min, max), false) } }
}

/** A node setting: a choice (menu), a whole number (− / +) or a toggle. */
@Composable
private fun PropRow(n: GNode, p: Prop, ed: NodeEd) {
    val v = ed.prop(n.id, p.key)
    val key = NodeGraph.key(n.id, p.key)
    Row(Modifier.fillMaxWidth().height(NodeLayout.PROP.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        when {
            p.toggle -> Text(
                (if (v == 1) "☑ " else "☐ ") + p.label, fontSize = 11.sp,
                modifier = Modifier.weight(1f).clickable { ed.setParam(key, if (v == 1) 0f else 1f, false) },
            )
            p.options.isNotEmpty() -> {
                var open by remember { mutableStateOf(false) }
                Box(Modifier.weight(1f)) {
                    Text(
                        p.options.getOrElse(v) { "?" } + " ▾", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable { open = true }.padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                    DropdownMenu(open, { open = false }) {
                        Text(p.label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                        p.options.forEachIndexed { i, o ->
                            DropdownMenuItem(
                                text = { Text(o, fontSize = 13.sp, fontWeight = if (i == v) FontWeight.SemiBold else FontWeight.Normal) },
                                onClick = { ed.setParam(key, i.toFloat(), false); open = false },
                                modifier = Modifier.height(34.dp),
                            )
                        }
                    }
                }
            }
            else -> {
                Text(p.label, fontSize = 11.sp, modifier = Modifier.weight(1f))
                Text("−", fontSize = 14.sp, modifier = Modifier.clickable(enabled = v > p.min) { ed.setParam(key, (v - 1).toFloat(), false) }.padding(horizontal = 8.dp))
                Text("$v", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Text("+", fontSize = 14.sp, modifier = Modifier.clickable(enabled = v < p.max) { ed.setParam(key, (v + 1).toFloat(), false) }.padding(horizontal = 8.dp))
            }
        }
    }
}

/** The Picture node's element: the pictures of the scene (stickers, texts, shapes) but this element. */
@Composable
private fun PictureRow(n: GNode, ed: NodeEd) {
    var open by remember { mutableStateOf(false) }
    val els = ed.doc.elements.filter { it.kind.pictured && it.id != ed.elId }
    val cur = els.firstOrNull { it.id == n.ref }
    Box(Modifier.fillMaxWidth().height(NodeLayout.PROP.dp).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(
            (cur?.let { it.name.ifBlank { it.kind.label } } ?: "Pick an element") + " ▾", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (cur == null) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable { open = true }.padding(horizontal = 6.dp, vertical = 3.dp),
        )
        DropdownMenu(open, { open = false }) {
            if (els.isEmpty()) Text("No other stickers, texts or shapes in the scene", fontSize = 12.sp, modifier = Modifier.padding(12.dp))
            els.forEach { el ->
                DropdownMenuItem(
                    text = { Text(el.name.ifBlank { el.kind.label }, fontSize = 13.sp) },
                    onClick = { ed.setGraph(false) { g -> g.copy(nodes = g.nodes.map { if (it.id == n.id) it.copy(ref = el.id) else it }) }; open = false },
                )
            }
        }
    }
}

// ---- the color ramp ---------------------------------------------------------------------------------

/** The stops of color ramp [id] in [m] (position, color), in their stored order. */
internal fun rampStops(m: VisualMod, id: String): List<Pair<Float, Int>> {
    val def = NodeLib.def(NodeLib.COLOR_RAMP)!!
    val n = NodePlansProp.ramp(m, id)
    return (0 until n).map { i ->
        (m.params["$id.s$i"] ?: def.input("s$i")!!.def[0]) to (m.colors["$id.c$i"] ?: def.input("c$i")!!.defColor)
    }
}

/** [m] with ramp [id]'s stops [st] (2..8, kept in this order: the node sorts them by position). */
internal fun withRamp(m: VisualMod, id: String, st: List<Pair<Float, Int>>): VisualMod {
    val s = st.take(8)
    if (s.size < 2) return m
    val p = m.params.filterKeys { k -> (0 until 8).none { k == "$id.s$it" } && k != "$id.n" }.toMutableMap()
    val c = m.colors.filterKeys { k -> (0 until 8).none { k == "$id.c$it" } }.toMutableMap()
    p["$id.n"] = s.size.toFloat()
    s.forEachIndexed { i, (pos, col) -> p["$id.s$i"] = pos.coerceIn(0f, 1f); c["$id.c$i"] = col }
    return m.copy(params = p, colors = c)
}

private object NodePlansProp {
    fun ramp(m: VisualMod, id: String) = com.subspace.stickerlab.anim.NodePlans.prop(m, id, "n").coerceIn(2, 8)
}

@Composable
private fun RampBar(id: String, m: VisualMod, modifier: Modifier) {
    val st = rampStops(m, id).sortedBy { it.first }
    Canvas(modifier.clip(RoundedCornerShape(4.dp)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))) {
        // a checkerboard behind (alpha)
        val sq = size.height / 2f
        var x = 0f; var k = 0
        while (x < size.width) {
            drawRect(if (k % 2 == 0) Color(0xFFBDBDBD) else Color.White, Offset(x, 0f), androidx.compose.ui.geometry.Size(sq, sq))
            drawRect(if (k % 2 == 1) Color(0xFFBDBDBD) else Color.White, Offset(x, sq), androidx.compose.ui.geometry.Size(sq, sq))
            x += sq; k++
        }
        val stops = st.map { (p, c) -> p.coerceIn(0f, 1f) to Color(c) }.toTypedArray()
        drawRect(Brush.horizontalGradient(*stops, startX = 0f, endX = size.width))
        for ((p, _) in st) drawLine(Color.Black, Offset(p * size.width, size.height * 0.6f), Offset(p * size.width, size.height), 2f)
    }
}

/** The stops of color ramp [id] in the gradient editor of the Gradient effect ([GradientStopsEditor]). */
@Composable
internal fun RampEditor(id: String, ed: NodeEd, m: VisualMod, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val st = rampStops(m, id).map { Gradients.Stop(it.first.coerceIn(0f, 1f), it.second) }
    // the picker and the property popup work on stored values: the stops are written out first
    fun stored() {
        val mm = ed.mod()
        val n = NodePlansProp.ramp(mm, id)
        if ((0 until n).any { "$id.c$it" !in mm.colors || "$id.s$it" !in mm.params }) ed.change(false) { x, g -> withRamp(x.copy(graph = g), id, rampStops(x, id)) }
    }
    Surface(modifier.fillMaxWidth().padding(8.dp), shape = RoundedCornerShape(12.dp), tonalElevation = 8.dp, shadowElevation = 8.dp) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Color ramp", fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                TextButton(onClick = onDone) { Text("Done") }
            }
            GradientStopsEditor(
                "ramp:${m.id}:$id", st,
                { list, live -> ed.change(live) { x, g -> withRamp(x.copy(graph = g), id, list.map { it.pos to it.color }) } },
                ed.commit,
                colorPath = { i -> stored(); Props.modColor(ed.elId, m.id, "$id.c$i") },
                title = { i -> "Color ramp: stop ${i + 1}" },
                onColor = ed.onColor,
                placePath = { i -> stored(); Props.modParam(ed.elId, m.id, "$id.s$i") },
            )
        }
    }
}
