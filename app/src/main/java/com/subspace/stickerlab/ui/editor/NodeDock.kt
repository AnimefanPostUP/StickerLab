package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.NodeCompiler
import com.subspace.stickerlab.anim.ST
import kotlin.math.abs

/*
 * A card's sockets as big labelled fields, to connect without aiming at the dots: the dock at the
 * canvas's bottom (the card selected) and the panel at its top (the card a wire is held over).
 */

/** Socket [key] of card [item] as a field: an input ([dst]: what a wire dropped on it goes into) or an output ([src]). */
internal class SockField(
    val item: String, val key: String, val input: Boolean, val label: String, val type: ST, val linked: Boolean,
    val src: Src? = null, val dst: Dst? = null,
) {
    val id get() = "$item|$input|$key"
}

/** The inputs and outputs of card [item] (a node or a group) of [v] as fields. */
internal fun sockFields(v: ScopeView, item: String): List<SockField> {
    val g = v.g
    v.node(item)?.let { l ->
        return l.ins.map { s ->
            // wired on its other socket ([GNode.ports]): it stays there
            val alt = v.inputTakenElsewhere(item, s.key, false)
            SockField(item, if (alt) ALT + s.key else s.key, true, s.label.ifBlank { s.key }, s.type, g.linkInto(item, s.key) != null, dst = Dst.Real(item, s.key, alt))
        } + l.outs.map { s ->
            SockField(item, s.key, false, s.label.ifBlank { "Out" }, NodeCompiler.outType(g, item, s.key), g.links.any { it.from == item && it.out == s.key }, src = Src.Real(item, s.key))
        }
    }
    v.group(item)?.let { gl ->
        return gl.ins.map { p ->
            SockField(item, p.port.key, true, p.label.ifBlank { p.sock.key }, p.sock.type, v.feed(item, p.port) != null, dst = Dst.Group(item, p.port.key))
        } + gl.outs.mapNotNull { p ->
            val r = p.port.targets.firstOrNull() ?: return@mapNotNull null
            SockField(item, p.port.key, false, p.label.ifBlank { "Out" }, NodeCompiler.outType(g, r.node, r.key), g.links.any { it.from == r.node && it.out == r.key && !g.inGroup(it.to, item) }, src = Src.Real(r.node, r.key))
        }
    }
    return emptyList()
}

/** A wire of [type] takes field [f] at its loose end: [out] = it comes from an output (so an input is wanted); not its own card's ([own]). */
internal fun takesWire(f: SockField, out: Boolean, type: ST, own: String?): Boolean =
    f.item != own && f.input == out && (if (out) converts(type, f.type) else converts(f.type, type))

/** Where the panels and their fields are on the screen (root px), for the finger holding a wire. */
internal class SockSpots {
    private val fields = HashMap<String, Pair<SockField, Rect>>()
    private val panels = HashMap<String, Rect>()

    /** Where the finger was when the top panel came up: under it already, it counts only once the finger has moved. */
    private var from: Offset? = null
    private var move = 0f

    fun field(panel: String, f: SockField, r: Rect) { fields["$panel|${f.id}"] = f to r }
    fun dropField(panel: String, f: SockField) { fields.remove("$panel|${f.id}") }
    fun panel(panel: String, r: Rect) { panels[panel] = r }
    fun dropPanel(panel: String) { panels.remove(panel) }
    fun cameUp(at: Offset, move: Float) { from = at; this.move = move }

    private fun live(panel: String, at: Offset): Boolean {
        if (panel != TOP) return true
        val f = from ?: return true
        if ((at - f).getDistance() <= move) return false
        from = null
        return true
    }

    /** The finger is on a panel: the canvas under it takes no wire and does not scroll. */
    fun over(at: Offset): Boolean = panels.any { (p, r) -> r.contains(at) && live(p, at) }

    /** The field under the finger. */
    fun at(at: Offset): SockField? = fields.entries.firstOrNull { (k, v) -> v.second.contains(at) && live(k.substringBefore('|'), at) }?.value?.first

    fun panelHeight(panel: String): Float = panels[panel]?.height ?: 0f

    companion object {
        const val DOCK = "dock"
        const val TOP = "top"
    }
}

/** What the fields need of the editor: the finger holding a wire (null: none) and the wire a drag on a field draws (root px). */
internal class SockDrag(
    val finger: () -> Offset?, val fits: (SockField) -> Boolean,
    val onStart: (SockField) -> Unit, val onMove: (Offset) -> Unit, val onEnd: () -> Unit,
)

/** The panel [name] around the fields: takes the touches on it (the canvas behind neither pans nor deselects). */
@Composable
internal fun SockPanel(name: String, spots: SockSpots, modifier: Modifier, content: @Composable () -> Unit) {
    DisposableEffect(name) { onDispose { spots.dropPanel(name) } }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier.onGloballyPositioned { spots.panel(name, it.boundsInRoot()) }.clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .claimsCanvas().pointerInput(Unit) { detectTapGestures { } }
            .padding(6.dp),
    ) { content() }
}

/** The dock: inputs on the left, outputs on the right, the card's [title] over them. */
@Composable
internal fun SockDock(title: String, fields: List<SockField>, spots: SockSpots, drag: SockDrag, held: Boolean, modifier: Modifier) {
    val ins = fields.filter { it.input }; val outs = fields.filter { !it.input }
    SockPanel(SockSpots.DOCK, spots, modifier) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 3.dp)) {
            val dim = MaterialTheme.colorScheme.onSurfaceVariant
            if (ins.isNotEmpty()) Text("INPUTS", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = dim)
            Text(title, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f).padding(horizontal = 6.dp))
            if (outs.isNotEmpty()) Text("OUTPUTS", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = dim)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (side in listOf(ins, outs)) if (side.isNotEmpty()) key(side === ins) {
                SockGrid(SockSpots.DOCK, side, spots, drag, held, Modifier.weight(columnsOf(side.size).coerceAtMost(3).toFloat()))
            }
        }
    }
}

/** Fields stand in two rows once there are more than this. */
private const val ONE_ROW = 2
private fun columnsOf(n: Int) = if (n > ONE_ROW) (n + 1) / 2 else n.coerceAtLeast(1)

/**
 * [fields] in one or two rows, as wide as there is room; too many scroll sideways (swiped, or with a
 * wire held at the left / right end).
 */
@Composable
internal fun SockGrid(panel: String, fields: List<SockField>, spots: SockSpots, drag: SockDrag, held: Boolean, modifier: Modifier) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current.density
    val box = remember { arrayOf(Rect.Zero) }
    val d by rememberUpdatedState(drag)
    LaunchedEffect(held) {
        if (!held) return@LaunchedEffect
        val edge = 34f * density
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1e9f).coerceAtMost(0.05f); last = now
            val p = d.finger() ?: continue
            val r = box[0]
            if (scroll.maxValue == 0 || !r.contains(p) || !spots.over(p)) continue
            val push = when {
                p.x < r.left + edge -> -(r.left + edge - p.x) / edge
                p.x > r.right - edge -> (p.x - (r.right - edge)) / edge
                else -> 0f
            }
            if (push != 0f) scroll.dispatchRawDelta(push * 420f * density * dt)
        }
    }
    BoxWithConstraints(modifier.onGloballyPositioned { box[0] = it.boundsInRoot() }) {
        val cols = columnsOf(fields.size)
        val gap = 6.dp
        val w = maxOf(88.dp, (maxWidth - gap * (cols - 1)) / cols)
        Column(Modifier.horizontalScroll(scroll), verticalArrangement = Arrangement.spacedBy(gap)) {
            for (row in fields.chunked(cols)) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (f in row) key(f.id) { SockCell(panel, f, spots, drag, scroll, Modifier.width(w)) }
            }
        }
    }
}

/** One field: its type's color, a dot (filled: wired) on the side of its socket, its name. Dragged: a wire from it. */
@Composable
private fun SockCell(panel: String, f: SockField, spots: SockSpots, drag: SockDrag, scroll: ScrollState, modifier: Modifier) {
    val d by rememberUpdatedState(drag)
    val field by rememberUpdatedState(f)
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    DisposableEffect(panel, f.id) { onDispose { spots.dropField(panel, f) } }
    val finger = drag.finger()
    val fits = finger == null || drag.fits(f)
    val over = finger != null && fits && spots.at(finger)?.id == f.id
    val col = typeColor(f.type)
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier.height(44.dp).onGloballyPositioned { coords[0] = it; spots.field(panel, f, it.boundsInRoot()) }
            .alpha(if (fits) 1f else 0.3f).clip(shape).background(col.copy(alpha = if (over) 0.55f else 0.2f))
            .border(if (over) 2.5.dp else 1.dp, if (over) MaterialTheme.colorScheme.onSurface else col, shape)
            .pointerInput(panel, f.id) {
                if (panel != SockSpots.DOCK) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var on = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        if (!on) {
                            // a second finger or the list's own scrolling: no wire
                            if (ch.isConsumed || ev.changes.count { it.pressed } > 1) return@awaitEachGesture
                            val m = ch.position - down.position
                            if (m.getDistance() <= viewConfiguration.touchSlop) continue
                            // sideways scrolls the fields when there are more; held a moment first it is a wire any way
                            if (scroll.maxValue > 0 && abs(m.x) > abs(m.y) && ch.uptimeMillis - down.uptimeMillis < SOCKET_GRAB) return@awaitEachGesture
                            on = true
                            d.onStart(field)
                        }
                        ch.consume()
                        coords[0]?.takeIf { it.isAttached }?.let { d.onMove(it.localToRoot(ch.position)) }
                    }
                    if (on) d.onEnd()
                }
            }
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        @Composable
        fun dot() = Box(Modifier.size(12.dp).clip(CircleShape).background(if (f.linked) col else androidx.compose.ui.graphics.Color.Transparent).border(2.dp, col, CircleShape))
        if (f.input) dot()
        Text(
            f.label, fontSize = 13.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = if (f.input) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
        )
        if (!f.input) dot()
    }
}
