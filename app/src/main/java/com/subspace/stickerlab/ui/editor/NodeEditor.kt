package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AlignHorizontalCenter
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Commit
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Polyline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.positionChanged
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.ui.draw.scale
import com.subspace.stickerlab.anim.Implicit
import com.subspace.stickerlab.anim.Sock
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.ui.common.ColorRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.subspace.stickerlab.anim.NodeCompiler
import com.subspace.stickerlab.anim.NodeDef
import com.subspace.stickerlab.anim.NodeCat
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.NodePlans
import com.subspace.stickerlab.anim.ST
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * The node editor of the Node effect (docs/node-effects.md §2): a panel over the bottom of the
 * editor (the preview stays visible above it) with the graph on a canvas that pans and zooms.
 * Every change goes through the effect ([VisualMod]): live while a finger moves, one undo step
 * when it lifts. Node cards are in NodeCards.kt.
 */

/** Opens the node editor of effect (element id, effect id); provided by the editor screen. */
val LocalNodeEditor = compositionLocalOf<((elId: String, modId: String) -> Unit)?> { null }

/** The add menu: where the new node goes (canvas dp) and the output it is linked from (dropped wire). */
private data class AddReq(val at: Offset, val from: Pair<String, String>? = null)

internal fun typeColor(t: ST): Color = when (t) {
    ST.FLOAT -> Color(0xFFA1A1A1)
    ST.VECTOR -> Color(0xFF7B6BE0)
    ST.COLOR -> Color(0xFFD9C83A)
    ST.IMAGE -> Color(0xFF2EC4B6)
    ST.ANY -> Color(0xFFBDBDBD)
}

/** What the node cards need from the editor. */
internal class NodeEd(
    val mod: () -> VisualMod,
    val elId: String,
    val doc: AnimDoc,
    val change: (live: Boolean, f: (VisualMod, NodeGraph) -> VisualMod) -> Unit,
    val commit: () -> Unit,
    val onColor: ColorOpener,
) {
    fun graph() = mod().graph ?: NodeDefaults.graph
    fun prop(node: String, key: String) = NodePlans.prop(mod(), node, key)
    fun setParam(key: String, v: Float, live: Boolean) = change(live) { m, g -> m.copy(graph = g, params = m.params + (key to v)) }
    fun setColor(key: String, v: Int, live: Boolean) = change(live) { m, g -> m.copy(graph = g, colors = m.colors + (key to v)) }
    fun setGraph(live: Boolean, f: (NodeGraph) -> NodeGraph) = change(live) { m, g -> m.copy(graph = f(g)) }
}

/**
 * The "Nodes" part of a Node effect's settings: the button to the editor, a summary, and the
 * values exposed from the graph ([NodeGraph.exposed]) as the effect's own settings.
 */
@Composable
internal fun NodeGraphSummary(m: VisualMod, elId: String, set: (VisualMod, Boolean) -> Unit, commit: () -> Unit, onColor: ColorOpener) {
    val g = m.graph ?: NodeDefaults.graph
    val errors = remember(g, m.params) { runCatching { NodePlans.of(g, m).errors }.getOrElse { emptyMap() } }
    val open = LocalNodeEditor.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        FilledTonalButton(onClick = { open?.invoke(elId, m.id) }, enabled = open != null, modifier = Modifier.height(34.dp)) {
            Text("Edit nodes", fontSize = 12.sp)
        }
        Column(Modifier.weight(1f)) {
            Text("${g.nodes.size} nodes · ${g.links.size} links", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (errors.isNotEmpty()) Text("${errors.size} to fix: ${errors.values.first()}", fontSize = 11.sp, color = MaterialTheme.colorScheme.error, maxLines = 1)
        }
    }
    val fields = remember(g) { exposedFields(g) }
    for (f in fields) {
        when (f.sock.type) {
            ST.COLOR -> {
                val path = Props.modColor(elId, m.id, f.key)
                ColorRow(
                    f.label, m.colors[f.key] ?: f.sock.defColor, PATTERN_COLORS,
                    onPick = { v -> set(m.copy(colors = m.colors + (f.key to v)), false) },
                    onCustom = {
                        if (f.key !in m.colors) set(m.copy(colors = m.colors + (f.key to f.sock.defColor)), false)
                        onColor("${m.title}: ${f.label}", path, PATTERN_COLORS)
                    },
                    propPath = path,
                )
            }
            else -> {
                val v = m.params[f.key] ?: f.def
                ParamControl(
                    exposedSpec(m, f, v), v,
                    { nv -> set(m.copy(params = m.params + (f.key to nv)), true) }, commit,
                    Props.modParam(elId, m.id, f.key),
                    track = if (f.part >= 0) null else nodeTrack(f.sock.key, f.sock.label),
                )
            }
        }
    }
    if (fields.isEmpty() && g.nodes.size > 1) Text(
        "Values of the nodes can show here: select a node, then its pin (Expose).", fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
    )
}

/** A value of the graph shown in the Effects tab: effect value [key] of input [sock] of [node] (a vector's part: [part] 0 / 1). */
internal class ExposedField(val key: String, val node: GNode, val sock: Sock, val part: Int, val label: String) {
    val def get() = sock.def.getOrElse(part.coerceAtLeast(0)) { 0f }
}

/** The values a node can expose: its unlinked inputs with a value of their own (vectors by part). */
internal fun exposable(g: NodeGraph, n: GNode, prop: (String, String) -> Int): List<Pair<String, Pair<Sock, Int>>> {
    val def = NodeLib.def(n.type) ?: return emptyList()
    return def.visibleInputs { k -> prop(n.id, k) }.filter { g.linkInto(n.id, it.key) == null }.flatMap { s ->
        val k = NodeGraph.key(n.id, s.key)
        when {
            s.type == ST.FLOAT -> listOf(k to (s to -1))
            s.type == ST.VECTOR && s.implicit == Implicit.NONE -> listOf("$k.x" to (s to 0), "$k.y" to (s to 1))
            s.type == ST.COLOR && s.implicit != Implicit.ELEMENT_COLOR -> listOf(k to (s to -1))
            else -> emptyList()
        }
    }
}

/** The exposed values of [g] that are still there (their node and input, unlinked), labelled. */
internal fun exposedFields(g: NodeGraph): List<ExposedField> {
    val raw = g.exposed.mapNotNull { key ->
        val n = g.node(key.substringBefore('.')) ?: return@mapNotNull null
        val def = NodeLib.def(n.type) ?: return@mapNotNull null
        val rest = key.substringAfter('.')
        val (sk, part) = when {
            rest.endsWith(".x") -> rest.dropLast(2) to 0
            rest.endsWith(".y") -> rest.dropLast(2) to 1
            else -> rest to -1
        }
        val s = def.input(sk) ?: return@mapNotNull null
        if (g.linkInto(n.id, sk) != null) return@mapNotNull null
        Triple(key, n, s to part)
    }
    // the input's name; the node's in front where two have the same
    fun base(t: Triple<String, GNode, Pair<Sock, Int>>) = t.third.first.label + when (t.third.second) { 0 -> " X"; 1 -> " Y"; else -> "" }
    val counts = raw.groupingBy { base(it) }.eachCount()
    return raw.map { t ->
        val b = base(t)
        ExposedField(t.first, t.second, t.third.first, t.third.second, if ((counts[b] ?: 0) > 1) "${NodeLib.def(t.second.type)?.label}: $b" else b)
    }
}

/** A slider for [f]: the input's own range, or (an open one) a range around its value ([NodeValues.spec]). */
private fun exposedSpec(m: VisualMod, f: ExposedField, v: Float): ParamSpec =
    com.subspace.stickerlab.anim.NodeValues.spec(m, f.key, v, f.label) ?: ParamSpec(f.key, f.label, -1f, 1f, f.def)

/**
 * The Node effect value at property path [path] that can show in the Effects tab ([NodeGraph.exposed]):
 * (element, effect, value key), or null (not a node's value, or one that cannot: linked, implicit).
 */
internal fun nodeExposable(doc: AnimDoc, path: String): Triple<String, String, String>? {
    val p = path.split('/')
    if (p.size != 5 || p[0] != "e" || (p[2] != "x" && p[2] != "xc")) return null
    val m = doc.element(p[1])?.mods?.firstOrNull { it.id == p[3] && it.type == com.subspace.stickerlab.data.ModType.NODE_FX } ?: return null
    val g = m.graph ?: NodeDefaults.graph
    val key = p[4]
    val n = g.node(key.substringBefore('.')) ?: return null
    if (exposable(g, n) { nn, k -> NodePlans.prop(m, nn, k) }.none { it.first == key }) return null
    return Triple(p[1], p[3], key)
}

/** The editor's modes (the floating buttons): moving and editing, picking many, working on wires. */
private enum class EdMode { NORMAL, SELECT, CONNECT }
private enum class SelTool { BOX, LASSO }
private enum class ConnTool(val label: String, val hint: String) {
    ADJUST("Adjust", "Adjust: drag a wire's handle to move its lane, tap a wire to pick it"),
    CUT("Cut", "Cut: drag across wires"),
    JUNCTION("Junction", "Junction lasso: drag across wires of one output to join them in a junction"),
    JUMPER("Jumper", "Jumper lasso: drag across wires to make them wireless (Jump in / out)"),
}

/** A wire being dragged: from [src] (to the finger) or, reversed, to [dst] (from the finger); [anchor] = the socket it started at. */
private data class WireDrag(val src: Src?, val dst: Dst?, val anchor: Offset, val end: Offset, val type: ST)

private val GREEN = Color(0xFF3F9A5A)
private val BLUE = Color(0xFF60A5FA)
private val RED = Color(0xFFEF5350)
private val YELLOW = Color(0xFFFACC15)

/**
 * The node editor of [m] (a Node effect of element [elId]) as a panel over the bottom of the
 * screen. [set] = the effect changed (live = more is coming; [commit] makes it one undo step).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun NodeEditorPanel(
    m: VisualMod,
    elId: String,
    doc: AnimDoc,
    set: (VisualMod, Boolean) -> Unit,
    commit: () -> Unit,
    onColor: ColorOpener,
    onClose: () -> Unit,
    onSave: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val cur by rememberUpdatedState(m)
    val graph = m.graph ?: NodeDefaults.graph
    val ed = remember(elId, doc, set, commit, onColor) {
        NodeEd({ cur }, elId, doc, { live, f ->
            val c = cur
            val r = f(c, c.graph ?: NodeDefaults.graph)
            // the groups' ports always fit their links
            set(r.graph?.let { r.copy(graph = it.tidyGroups()) } ?: r, live)
        }, commit, onColor)
    }
    val errors = remember(graph, m.params) { runCatching { NodePlans.of(graph, m).errors }.getOrElse { mapOf("graph" to (it.message ?: "error")) } }
    val loops = remember(graph) { NodeCompiler.loopLinks(graph) }
    val density = LocalDensity.current.density

    var selection by remember { mutableStateOf(setOf<String>()) }
    var scope by remember { mutableStateOf<String?>(null) }
    val sc = scope?.takeIf { graph.group(it) != null }
    var mode by remember { mutableStateOf(EdMode.NORMAL) }
    var selTool by remember { mutableStateOf(SelTool.BOX) }
    var connTool by remember { mutableStateOf(ConnTool.ADJUST) }
    var selLink by remember { mutableStateOf<GLink?>(null) }
    var stroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var heightFrac by remember { mutableFloatStateOf(0.58f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var zoom by remember { mutableFloatStateOf(0.85f) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var fitted by remember { mutableStateOf<String?>("-") }
    var wire by remember { mutableStateOf<WireDrag?>(null) }
    var moving by remember { mutableStateOf<Pair<Set<String>, Offset>?>(null) }
    var laneDrag by remember { mutableStateOf<Pair<GLink, Float>?>(null) }
    var addReq by remember { mutableStateOf<AddReq?>(null) }
    var rampFor by remember { mutableStateOf<String?>(null) }
    var exposeFor by remember { mutableStateOf<String?>(null) }
    var renameFor by remember { mutableStateOf<String?>(null) }

    fun toScreen(w: Offset) = Offset(w.x * density * zoom + pan.x, w.y * density * zoom + pan.y)
    fun toWorld(s: Offset) = Offset((s.x - pan.x) / (density * zoom), (s.y - pan.y) / (density * zoom))
    fun layoutOf(n: GNode): NodeLayout = NodeLayout.of(n, ed::prop)
    fun shift(id: String): Offset = moving?.takeIf { id in it.first }?.second ?: Offset.Zero
    val view = ScopeView(graph, sc, ::layoutOf, ::shift)
    fun viewNow() = ScopeView(ed.graph(), sc, ::layoutOf, ::shift)

    fun fit() {
        val boxes = viewNow().boxes().values
        if (boxes.isEmpty() || size.width == 0) return
        val x0 = boxes.minOf { it.left } - 24f; val y0 = boxes.minOf { it.top } - 24f
        val x1 = boxes.maxOf { it.right } + 24f; val y1 = boxes.maxOf { it.bottom } + 24f
        val z = min(size.width / ((x1 - x0) * density), size.height / ((y1 - y0) * density)).coerceIn(0.3f, 1.2f)
        zoom = z
        pan = Offset((size.width - (x1 - x0) * density * z) / 2f - x0 * density * z, (size.height - (y1 - y0) * density * z) / 2f - y0 * density * z)
    }
    // fitted once per scope shown (and when the panel first has a size)
    LaunchedEffect(size, sc) { if (size.width > 0 && fitted != (sc ?: "")) { fit(); fitted = sc ?: "" } }

    fun open(groupId: String?) { scope = groupId; selection = emptySet(); selLink = null }

    /** Taps on a card: picks it (the selection mode: adds or removes it). */
    fun tapItem(id: String) {
        selection = if (mode == EdMode.SELECT) (if (id in selection) selection - id else selection + id) else setOf(id)
    }

    fun moveItem(id: String, d: Offset) {
        if (id != SCOPE_IN && id != SCOPE_OUT && id !in selection) selection = if (mode == EdMode.SELECT) selection + id else setOf(id)
        val set = if (id == SCOPE_IN || id == SCOPE_OUT) setOf(id) else selection + id
        moving = set to ((moving?.second ?: Offset.Zero) + d)
    }

    fun moveEnd() {
        val (ids, off) = moving ?: return
        moving = null
        ed.setGraph(false) { g ->
            g.copy(
                nodes = g.nodes.map { if (it.id in ids) it.copy(x = it.x + off.x, y = it.y + off.y) else it },
                groups = g.groups.map { gr ->
                    var r = if (gr.id in ids) gr.copy(x = gr.x + off.x, y = gr.y + off.y) else gr
                    if (gr.id == sc && SCOPE_IN in ids) r = r.copy(inX = r.inX + off.x, inY = r.inY + off.y)
                    if (gr.id == sc && SCOPE_OUT in ids) r = r.copy(outX = r.outX + off.x, outY = r.outY + off.y)
                    r
                },
            )
        }
    }

    /**
     * Tapped output [out] of node [id] (shown at [at]): the Preview node moves next to it (made if
     * there is none), is linked from it and shown; tapped again while shown: the preview is off.
     */
    fun viewOutput(id: String, out: String, at: Offset) {
        val g0 = ed.graph()
        val v0 = g0.nodes.firstOrNull { it.type == NodeLib.VIEWER }
        val cur0 = v0?.let { g0.linkInto(it.id, "in") }
        if (v0 != null && g0.view == v0.id && cur0?.from == id && cur0.out == out) {
            ed.setGraph(false) { it.copy(view = null) }
            return
        }
        // its input level with the output, a short wire away
        val p = Offset(at.x + 36f, at.y - NodeLayout.HEAD - NodeLayout.ROW / 2)
        ed.setGraph(false) { g ->
            val vid = v0?.id ?: g.newId()
            val nodes = if (v0 == null) g.nodes + GNode(vid, NodeLib.VIEWER, p.x, p.y, group = sc)
            else g.nodes.map { if (it.id == vid) it.copy(x = p.x, y = p.y, collapsed = false, muted = false, group = sc) else it }
            g.copy(nodes = nodes).withLink(GLink(id, out, vid, "in")).copy(view = vid)
        }
    }

    fun addNode(def: NodeDef, req: AddReq) {
        ed.setGraph(false) { g ->
            val id = g.newId()
            var ng = g.copy(nodes = g.nodes + GNode(id, def.id, req.at.x, req.at.y, group = sc, ref = if (def.id == NodeGraph.JUMP_IN) nextJump(g) else ""))
            req.from?.let { (from, out) ->
                val t = NodeCompiler.outType(g, from, out)
                val ins = def.ins.filter { !it.hidden }
                val target = ins.firstOrNull { it.type == t } ?: (if (t == ST.IMAGE) null else ins.firstOrNull { it.type != ST.IMAGE }) ?: ins.firstOrNull()
                if (target != null) ng = ng.withLink(GLink(from, out, id, target.key))
            }
            selection = setOf(id)
            ng
        }
    }

    /** Where socket ([item], [key]) is in the scope shown. */
    fun socketAt(v: ScopeView, item: String, key: String, input: Boolean): Offset? = when (item) {
        SCOPE_IN -> v.inCard?.pos(key)
        SCOPE_OUT -> v.outCard?.pos(key)
        else -> v.node(item)?.let { if (input) it.inPos(key) else it.outPos(key) } ?: v.group(item)?.let { if (input) it.inPos(key) else it.outPos(key) }
    }

    /** A wire starts at socket [key] of card [item] (an input: its link picked up, or a wire back to an output). */
    fun startWire(item: String, key: String, input: Boolean) {
        val g = ed.graph()
        val v = viewNow()
        val at = socketAt(v, item, key, input) ?: return
        if (item != SCOPE_IN && item != SCOPE_OUT) selection = if (mode == EdMode.SELECT) selection + item else setOf(item)
        fun typeOut(n: String, k: String) = NodeCompiler.outType(g, n, k)
        wire = when (item) {
            SCOPE_IN -> WireDrag(if (key == NEW_PORT) Src.ScopeInNew else Src.ScopeIn(key), null, at, at, v.inCard?.ports?.firstOrNull { it.port.key == key }?.sock?.type ?: ST.ANY)
            SCOPE_OUT -> WireDrag(null, if (key == NEW_PORT) Dst.ScopeOutNew else Dst.ScopeOut(key), at, at, ST.ANY)
            else -> {
                val gl = v.group(item)
                when {
                    gl != null && !input -> gl.outs.firstOrNull { it.port.key == key }?.port?.targets?.firstOrNull()?.let { r -> WireDrag(Src.Real(r.node, r.key), null, at, at, typeOut(r.node, r.key)) }
                    gl != null -> {
                        val p = gl.ins.firstOrNull { it.port.key == key } ?: return
                        val fed = v.feed(item, p.port)
                        if (fed != null) {
                            // pick the wire up: off every input it fed
                            ed.setGraph(true) { gg -> gg.copy(links = gg.links.filterNot { l -> l.from == fed.from && l.out == fed.out && p.port.targets.any { it.node == l.to && it.key == l.input } }) }
                            WireDrag(Src.Real(fed.from, fed.out), null, v.ends(fed)?.first ?: at, at, typeOut(fed.from, fed.out))
                        } else WireDrag(null, Dst.Group(item, key), at, at, p.sock.type)
                    }
                    !input -> WireDrag(Src.Real(item, key), null, at, at, typeOut(item, key))
                    else -> {
                        val l = g.linkInto(item, key)
                        if (l != null) {
                            // pick the wire up (Blender): from its output, this input let go
                            ed.setGraph(true) { gg -> gg.copy(links = gg.links.filterNot { it.same(l) }) }
                            WireDrag(Src.Real(l.from, l.out), null, v.ends(l)?.first ?: at, at, typeOut(l.from, l.out))
                        } else WireDrag(null, Dst.Real(item, key), at, at, g.node(item)?.let { NodeLib.def(it.type)?.input(key)?.type } ?: ST.ANY)
                    }
                }
            }
        }
    }

    /** Ends a wire: linked to the socket under its end, or (an output's wire on nothing) the add menu there. */
    fun drop(w: WireDrag) {
        val v = viewNow()
        val reach = 26f / zoom
        if (w.src != null) {
            val hit = v.inputs().minByOrNull { (it.first - w.end).getDistance() }?.takeIf { (it.first - w.end).getDistance() <= reach }
            if (hit != null) ed.setGraph(true) { connect(it, sc, w.src, hit.second) }
            else if (w.src is Src.Real) addReq = AddReq(w.end, w.src.node to w.src.out)
        } else if (w.dst != null) {
            val hit = v.outputs().minByOrNull { (it.first - w.end).getDistance() }?.takeIf { (it.first - w.end).getDistance() <= reach }
            if (hit != null) ed.setGraph(true) { connect(it, sc, hit.second, w.dst) }
        }
        commit()
    }

    /** Items [items] packed into a new group (the Output stays out). */
    fun pack(items: Set<String>) {
        val g = ed.graph()
        val nodeIds = items.filter { g.node(it)?.let { n -> n.type != NodeLib.OUTPUT } == true }.toSet()
        val groupIds = items.filter { g.group(it) != null }.toSet()
        if (nodeIds.isEmpty() && groupIds.isEmpty()) return
        val boxes = viewNow().boxes().filterKeys { it in nodeIds || it in groupIds }.values
        val x0 = boxes.minOf { it.left }; val y0 = boxes.minOf { it.top }; val x1 = boxes.maxOf { it.right }
        val id = g.newGroupId()
        val name = "Group ${id.removePrefix("g")}"
        ed.setGraph(false) { gg -> gg.pack(id, name, nodeIds, groupIds, sc, x0, y0, (x0 - 180f) to y0, (x1 + 40f) to y0) }
        selection = setOf(id)
    }

    fun copySelection() {
        if (mode == EdMode.CONNECT) {
            val l = selLink ?: return
            val d = graph.node(l.from)?.let { NodeLib.def(it.type) }
            NodeClipboard.add(NodeClipboard.Socket("${d?.label ?: l.from} › ${d?.output(l.out)?.label?.ifBlank { null } ?: l.out} (Out)", m.id, l.from, l.out))
            return
        }
        copyItems(viewNow(), m, selection - SCOPE_IN - SCOPE_OUT)?.let { NodeClipboard.add(it) }
    }

    fun paste(e: NodeClipboard.Entry? = NodeClipboard.current()) {
        when (e) {
            is NodeClipboard.Nodes -> {
                val at = toWorld(Offset(size.width * 0.3f, size.height * 0.25f))
                ed.change(false) { mm, g -> pasteNodes(mm, g, e, sc, at).also { selection = it.second }.first }
            }
            is NodeClipboard.Values -> ed.change(false) { mm, g -> pasteValues(mm.copy(graph = g), g, e, viewNow().realNodes(selection)) }
            is NodeClipboard.Socket -> if (e.mod == m.id) ed.setGraph(false) { g -> pasteLink(g, e, viewNow().realNodes(selection), ed::prop) }
            null -> {}
        }
    }

    fun deleteSelection() {
        if (mode == EdMode.CONNECT) {
            val l = selLink ?: return
            ed.setGraph(false) { g -> cutLinks(g, listOf(l)) }
            selLink = null
            return
        }
        val items = selection - SCOPE_IN - SCOPE_OUT
        if (items.isEmpty()) return
        ed.change(false) { mm, g -> deleteItems(mm, g, items) }
        selection = emptySet()
    }

    /** What a node's or group's "…" offers (on the selection when [id] is in it). */
    fun actionsFor(id: String): List<NodeAction> {
        val g = ed.graph()
        val items = if (id in selection) selection - SCOPE_IN - SCOPE_OUT else setOf(id)
        val gr = g.group(id)
        if (gr != null) return listOf(
            NodeAction("Open group", Icons.Filled.OpenInFull) { open(id) },
            NodeAction("Rename", Icons.Filled.Edit) { renameFor = id },
            NodeAction("Unpack", Icons.Filled.Unarchive, BLUE) { ed.setGraph(false) { it.unpack(id) }; selection = emptySet() },
            NodeAction("Copy", Icons.Filled.ContentCopy, BLUE) { copyItems(viewNow(), cur, items)?.let { NodeClipboard.add(it) } },
            NodeAction("Pack into a group", Icons.Filled.Inventory2, GROUP_COLOR) { pack(items) },
            NodeAction("Delete", Icons.Filled.Delete, RED) { ed.change(false) { mm, gg -> deleteItems(mm, gg, items) }; selection = emptySet() },
        )
        val n = g.node(id) ?: return emptyList()
        val d = NodeLib.def(n.type)
        val firstOut = d?.outs?.firstOrNull()
        val vals = NodeClipboard.entries.firstOrNull { it is NodeClipboard.Values && it.type == n.type } as? NodeClipboard.Values
        val viewing = g.view != null && g.linkInto(g.view, "in")?.let { it.from == id } == true
        return buildList {
            if (firstOut != null) add(NodeAction("Preview output", Icons.Filled.Visibility, Color(0xFFB69DF8), on = viewing) {
                viewNow().node(id)?.outPos(firstOut.key)?.let { viewOutput(id, firstOut.key, it) }
            })
            if (n.type != NodeLib.OUTPUT) add(NodeAction(if (n.muted) "Enable node" else "Disable node", Icons.Filled.Block, on = n.muted) {
                ed.setGraph(false) { gg -> gg.copy(nodes = gg.nodes.map { if (it.id in items && it.type != NodeLib.OUTPUT) it.copy(muted = !n.muted) else it }) }
            })
            add(NodeAction("Copy", Icons.Filled.ContentCopy, BLUE, enabled = n.type != NodeLib.OUTPUT) { copyItems(viewNow(), cur, items)?.let { NodeClipboard.add(it) } })
            add(NodeAction("Copy values", Icons.Filled.ContentCopy, BLUE) { NodeClipboard.add(copyValues(cur, n)) })
            if (vals != null) add(NodeAction("Paste values (${vals.label})", Icons.Filled.ContentPaste, BLUE) { ed.change(false) { mm, gg -> pasteValues(mm.copy(graph = gg), gg, vals, items) } })
            if (firstOut != null) add(NodeAction("Link socket (${d.label} › ${firstOut.label.ifBlank { "out" }})", Icons.Filled.Link, GREEN) {
                NodeClipboard.add(NodeClipboard.Socket("${d.label} › ${firstOut.label.ifBlank { "out" }} (Out)", cur.id, id, firstOut.key))
            })
            if (exposable(g, n, ed::prop).isNotEmpty()) add(NodeAction("Show values in the Effects tab", Icons.Filled.PushPin, on = g.exposed.any { it.startsWith("$id.") }) { exposeFor = id })
            if (n.type != NodeLib.OUTPUT) add(NodeAction(if (items.size > 1) "Pack ${items.size} into a group" else "Pack into a group", Icons.Filled.Inventory2, GROUP_COLOR) { pack(items) })
            if (n.type != NodeLib.OUTPUT) add(NodeAction("Delete", Icons.Filled.Delete, RED) { ed.change(false) { mm, gg -> deleteItems(mm, gg, items) }; selection = emptySet() })
        }
    }

    /** A drawn stroke (canvas dp) finished: what the tool does with it. */
    fun finishStroke(pts: List<Offset>) {
        val v = viewNow()
        when (mode) {
            EdMode.SELECT -> {
                val boxes = v.boxes().filterKeys { it != SCOPE_IN && it != SCOPE_OUT }
                val hit = if (selTool == SelTool.BOX) {
                    val r = Rect(min(pts.first().x, pts.last().x), min(pts.first().y, pts.last().y), max(pts.first().x, pts.last().x), max(pts.first().y, pts.last().y))
                    boxes.filterValues { it.overlaps(r) }.keys
                } else boxes.filterValues { insideLasso(pts, it.center) }.keys
                selection = selection + hit
            }
            EdMode.CONNECT -> {
                val hits = crossed(v, pts)
                if (hits.isEmpty()) return
                when (connTool) {
                    ConnTool.CUT -> ed.setGraph(false) { g -> cutLinks(g, hits.map { it.first }) }
                    ConnTool.JUNCTION -> ed.setGraph(false) { g -> junction(g, hits, sc) }
                    ConnTool.JUMPER -> ed.setGraph(false) { _ -> jumper(viewNow(), hits) }
                    ConnTool.ADJUST -> {}
                }
                selLink = null
            }
            EdMode.NORMAL -> {}
        }
    }

    Surface(
        modifier.fillMaxWidth().fillMaxHeight(heightFrac),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        tonalElevation = 4.dp, shadowElevation = 12.dp,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column {
            // ---- toolbar: by mode ----
            val tint = when (mode) { EdMode.SELECT -> MaterialTheme.colorScheme.primary; EdMode.CONNECT -> YELLOW; EdMode.NORMAL -> null }
            Row(
                Modifier.fillMaxWidth().height(44.dp)
                    .then(if (tint != null) Modifier.background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.22f), MaterialTheme.colorScheme.surfaceContainer))) else Modifier)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (mode) {
                    EdMode.NORMAL -> Text(sc?.let { graph.group(it)?.name } ?: "Nodes", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 6.dp, end = 4.dp))
                    EdMode.SELECT -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ToolPill(Icons.Filled.SelectAll, "Box", selTool == SelTool.BOX) { selTool = SelTool.BOX }
                        ToolPill(Icons.Filled.Gesture, "Lasso", selTool == SelTool.LASSO) { selTool = SelTool.LASSO }
                    }
                    EdMode.CONNECT -> Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        ToolPill(Icons.Filled.Route, ConnTool.ADJUST.label, connTool == ConnTool.ADJUST, YELLOW) { connTool = ConnTool.ADJUST }
                        ToolPill(Icons.Filled.ContentCut, ConnTool.CUT.label, connTool == ConnTool.CUT, YELLOW) { connTool = ConnTool.CUT }
                        ToolPill(Icons.Filled.Commit, ConnTool.JUNCTION.label, connTool == ConnTool.JUNCTION, YELLOW) { connTool = ConnTool.JUNCTION }
                        ToolPill(Icons.Filled.Bolt, ConnTool.JUMPER.label, connTool == ConnTool.JUMPER, YELLOW) { connTool = ConnTool.JUMPER }
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                    ToolButton(Icons.Filled.Add, "Add a node", GREEN) { addReq = AddReq(toWorld(Offset(size.width / 2f, size.height / 3f))) }
                    ToolButton(Icons.Filled.ContentCopy, if (mode == EdMode.CONNECT) "Copy the wire's output" else "Copy", BLUE, enabled = if (mode == EdMode.CONNECT) selLink != null else selection.isNotEmpty()) { copySelection() }
                    PasteButton(enabled = NodeClipboard.entries.isNotEmpty()) { paste() }
                    if (mode == EdMode.SELECT) ToolButton(Icons.Filled.Inventory2, "Pack into a group", GROUP_COLOR, enabled = selection.any { it != SCOPE_IN && it != SCOPE_OUT }) { pack(selection) }
                    ToolButton(Icons.Filled.Delete, if (mode == EdMode.CONNECT) "Delete the wire" else "Delete", RED, enabled = if (mode == EdMode.CONNECT) selLink != null else selection.any { graph.node(it)?.type != NodeLib.OUTPUT }) { deleteSelection() }
                    if (mode == EdMode.CONNECT) WireActions(graph, ed, onAutoSpace = { ed.setGraph(false) { autoSpace(viewNow()) } }, selLink = selLink, onDisconnect = { deleteSelection() })
                    else MoreActions(
                        title = selection.singleOrNull()?.let { id -> graph.node(id)?.let { NodeLib.def(it.type)?.label } ?: graph.group(id)?.name },
                        actions = { selection.firstOrNull()?.let { actionsFor(it) }.orEmpty() + NodeAction("Save as a prefab (Prefabs › Node effects)", Icons.Filled.BookmarkAdd) { onSave() } },
                        onPaste = { paste(it) },
                    )
                    if (mode == EdMode.SELECT) Text("${selection.size} selected", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 4.dp))
                    if (mode == EdMode.NORMAL) ToolButton(Icons.Filled.Close, "Close", null) { onClose() }
                    else ToolButton(Icons.Filled.Check, "Done", MaterialTheme.colorScheme.primary) { mode = EdMode.NORMAL; selLink = null }
                }
            }
            // ---- status: where (inside a group), what is wrong, what is previewed, what the tool does ----
            if (sc != null) {
                val chain = generateSequence(graph.group(sc)) { gr -> gr.parent?.let { graph.group(it) } }.toList().reversed()
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", Modifier.size(18.dp).clip(CircleShape).clickable { open(graph.group(sc)?.parent) }, tint = MaterialTheme.colorScheme.primary)
                    Text("Nodes", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { open(null) }.padding(horizontal = 6.dp))
                    for (gr in chain) {
                        Text("›", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(gr.name, fontSize = 11.sp, fontWeight = if (gr.id == sc) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.clickable { open(gr.id) }.padding(horizontal = 6.dp))
                    }
                }
            }
            val errorText = errors.entries.firstOrNull()?.let { (id, msg) -> (graph.node(id)?.let { NodeLib.def(it.type)?.label } ?: "Graph") + ": " + msg }
            val hint = when (mode) {
                EdMode.SELECT -> if (selTool == SelTool.BOX) "Box: drag a box around nodes, tap a node to add or remove it" else "Lasso: draw around nodes, tap a node to add or remove it"
                EdMode.CONNECT -> connTool.hint + " · Line: " + listOf("Rounded", "Curved", "Straight")[graph.lineStyle.coerceIn(0, 2)]
                EdMode.NORMAL -> null
            }
            when {
                errorText != null -> Text(errorText, fontSize = 11.sp, color = MaterialTheme.colorScheme.error, maxLines = 2, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
                hint != null -> Text(hint, fontSize = 11.sp, color = tint ?: MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
                graph.view != null -> {
                    val vn = graph.node(graph.view)
                    // the Preview node: what is linked into it
                    val what = if (vn?.type == NodeLib.VIEWER) graph.linkInto(vn.id, "in")?.let { l ->
                        val fn = graph.node(l.from)
                        val fd = fn?.let { NodeLib.def(it.type) }
                        val ol = fd?.outLabel?.invoke(l.out) { k -> ed.prop(fn.id, k) } ?: fd?.output(l.out)?.label
                        listOfNotNull(fd?.label, ol?.takeIf { it.isNotBlank() && (fd?.outs?.size ?: 0) > 1 }).joinToString(" › ")
                    } ?: "nothing (link an output into Preview)" else vn?.let { NodeLib.def(it.type)?.label } ?: ""
                    Text("Previewing $what alone (tap the output again or the eye: back to the Output and the scene)", fontSize = 11.sp, color = MaterialTheme.colorScheme.tertiary, maxLines = 2, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
                }
            }
            // ---- canvas ----
            val bg = MaterialTheme.colorScheme.surfaceContainerLowest
            val dot = MaterialTheme.colorScheme.outlineVariant
            val accent = MaterialTheme.colorScheme.primary
            val plain = MaterialTheme.colorScheme.outline
            val drawing = mode == EdMode.SELECT || (mode == EdMode.CONNECT && connTool != ConnTool.ADJUST)
            Box(
                Modifier.weight(1f).fillMaxWidth().clipToBounds().background(bg)
                    .onSizeChanged { size = it }
                    .pointerInput(drawing) {
                        // one finger: pans (or, with a drawing tool, draws its stroke); two: pan and zoom
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val pts = arrayListOf(down.position)
                            var last = down.position
                            var multi = false
                            var stop = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                val pressed = ev.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                // a card took the gesture (its header or a socket)
                                if (ev.changes.any { it.isConsumed }) { stop = true; break }
                                if (pressed.size > 1) {
                                    multi = true
                                    stroke = emptyList()
                                    val z = ev.calculateZoom(); val p = ev.calculatePan(); val c = ev.calculateCentroid()
                                    val nz = (zoom * z).coerceIn(0.3f, 2f)
                                    pan = c - (c - pan) * (nz / zoom) + p
                                    zoom = nz
                                    ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                } else if (!multi) {
                                    val ch = pressed[0]
                                    if (ch.positionChanged()) {
                                        if (drawing) { pts += ch.position; stroke = pts.map(::toWorld) } else pan += ch.position - last
                                        last = ch.position
                                        ch.consume()
                                    }
                                }
                            }
                            if (!multi && !stop && drawing && pts.size > 2) finishStroke(pts.map(::toWorld))
                            stroke = emptyList()
                        }
                    }
                    .pointerInput(mode) {
                        detectTapGestures(
                            onTap = { p ->
                                if (mode == EdMode.CONNECT) {
                                    val w = toWorld(p)
                                    val g = ed.graph()
                                    selLink = viewNow().shown().map { (l, e) -> l to distanceTo(wirePolyline(e.first, e.second, l.lane, g.lineStyle), w) }
                                        .filter { it.second <= 12f / zoom }.minByOrNull { it.second }?.first
                                } else selection = emptySet()
                            },
                            onDoubleTap = { if (mode == EdMode.NORMAL) addReq = AddReq(toWorld(it)) },
                        )
                    },
            ) {
                val style = graph.lineStyle
                val selReal = remember(selection, graph, sc) { view.realNodes(selection) }
                val routes = view.shown().map { (l, e) ->
                    val lane = laneDrag?.takeIf { it.first.same(l) }?.second ?: l.lane
                    Triple(l, e, wireCorners(e.first, e.second, lane, style))
                }
                Canvas(Modifier.fillMaxSize()) {
                    // the dot grid, moving with the canvas
                    val step = 24f * density * zoom
                    if (step > 6f) {
                        var x = pan.x % step; while (x < this.size.width) {
                            var y = pan.y % step; while (y < this.size.height) { drawCircle(dot, 1.2f * density, Offset(x, y)); y += step }
                            x += step
                        }
                    }
                    val ups = if (style == NodeGraph.WIRE_CURVED) null else uprightsOf(routes.map { it.third })
                    for ((l, _, c) in routes) {
                        val from = if (graph.plainWires) plain else typeColor(NodeCompiler.outType(graph, l.from, l.out))
                        val to = if (graph.plainWires) plain else graph.node(l.to)?.let { NodeLib.def(it.type)?.input(l.input)?.type }?.let { if (it == ST.ANY) null else typeColor(it) } ?: from
                        val bad = l in loops || l.to in errors
                        val glow = when {
                            selLink?.same(l) == true -> YELLOW
                            mode == EdMode.CONNECT -> null
                            l.from in selReal || l.to in selReal -> accent
                            else -> null
                        }
                        drawWire(c, style, if (bad) Color(0xFFE5484D) else from, if (bad) Color(0xFFE5484D) else to, density * zoom, ::toScreen, ups, glow)
                    }
                    // the stroke being drawn: a box, a lasso or a tool's line
                    if (stroke.size > 1) {
                        val col = if (mode == EdMode.SELECT) accent else when (connTool) { ConnTool.CUT -> RED; ConnTool.JUMPER -> YELLOW; else -> accent }
                        val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f * density, 5f * density))
                        if (mode == EdMode.SELECT && selTool == SelTool.BOX) {
                            val a = toScreen(stroke.first()); val b = toScreen(stroke.last())
                            val tl = Offset(min(a.x, b.x), min(a.y, b.y))
                            val sz = androidx.compose.ui.geometry.Size(abs(a.x - b.x), abs(a.y - b.y))
                            drawRect(col.copy(alpha = 0.12f), tl, sz)
                            drawRect(col, tl, sz, style = Stroke(1.5f * density, pathEffect = dash))
                        } else {
                            val p = Path().apply { stroke.forEachIndexed { i, w -> val s = toScreen(w); if (i == 0) moveTo(s.x, s.y) else lineTo(s.x, s.y) }; if (mode == EdMode.SELECT) close() }
                            if (mode == EdMode.SELECT) drawPath(p, col.copy(alpha = 0.12f))
                            drawPath(p, col, style = Stroke(2f * density, pathEffect = dash, cap = StrokeCap.Round))
                        }
                    }
                }
                for (lay in view.nodes) key(lay.n.id) {
                    val n = lay.n
                    NodeCard(
                        lay, ed, m, toScreen(Offset(n.x, n.y)), zoom, n.id in selection && mode != EdMode.SELECT, errors[n.id],
                        linked = graph.links.filter { it.to == n.id }.map { it.input }.toSet(),
                        onSelect = { tapItem(n.id) },
                        onMove = { d -> moveItem(n.id, d) },
                        onMoveEnd = { moveEnd() },
                        onWireStart = { k, input -> startWire(n.id, k, input) },
                        onWireMove = { d -> wire = wire?.let { it.copy(end = it.end + d) } },
                        onWireEnd = { wire?.let { drop(it) }; wire = null },
                        onRamp = { rampFor = n.id },
                        onOutTap = { k -> lay.outPos(k)?.let { viewOutput(n.id, k, it) } },
                        picked = mode == EdMode.SELECT && n.id in selection,
                        actions = { actionsFor(n.id) },
                    )
                }
                for (gl in view.groups) key(gl.gr.id) {
                    val gr = gl.gr
                    GroupCard(
                        gl, view, ed, m, toScreen(Offset(gl.x, gl.y)), zoom, gr.id in selection && mode != EdMode.SELECT, mode == EdMode.SELECT && gr.id in selection,
                        error = errors.keys.any { graph.inGroup(it, gr.id) },
                        onSelect = { tapItem(gr.id) },
                        onMove = { d -> moveItem(gr.id, d) },
                        onMoveEnd = { moveEnd() },
                        onOpen = { open(gr.id) },
                        onWireStart = { k, input -> startWire(gr.id, k, input) },
                        onWireMove = { d -> wire = wire?.let { it.copy(end = it.end + d) } },
                        onWireEnd = { wire?.let { drop(it) }; wire = null },
                        onOutTap = { k -> gl.outs.firstOrNull { it.port.key == k }?.port?.targets?.firstOrNull()?.let { r -> gl.outPos(k)?.let { viewOutput(r.node, r.key, it) } } },
                        actions = { actionsFor(gr.id) },
                    )
                }
                for ((pl, id) in listOfNotNull(view.inCard?.let { it to SCOPE_IN }, view.outCard?.let { it to SCOPE_OUT })) key(id) {
                    PortCard(
                        pl, toScreen(Offset(pl.x, pl.y)), zoom,
                        onMove = { d -> moveItem(id, d) }, onMoveEnd = { moveEnd() },
                        onWireStart = { k -> startWire(id, k, id == SCOPE_OUT) },
                        onWireMove = { d -> wire = wire?.let { it.copy(end = it.end + d) } },
                        onWireEnd = { wire?.let { drop(it) }; wire = null },
                        removable = { k ->
                            val here = graph.group(sc)
                            if (id == SCOPE_IN) here?.ins?.firstOrNull { it.key == k }?.let { view.feed(here.id, it) == null } == true
                            else here?.outs?.firstOrNull { it.key == k }?.targets?.firstOrNull()?.let { r -> graph.links.none { it.from == r.node && it.out == r.key && !graph.inGroup(it.to, here.id) } } == true
                        },
                        onRemove = { k -> ed.setGraph(false) { g -> g.copy(groups = g.groups.map { gr -> if (gr.id != sc) gr else if (id == SCOPE_IN) gr.copy(ins = gr.ins.filterNot { it.key == k }) else gr.copy(outs = gr.outs.filterNot { it.key == k }) }) } },
                    )
                }
                // the Adjust tool: a handle on every wire's upright part (drag: its lane)
                if (mode == EdMode.CONNECT && connTool == ConnTool.ADJUST && style != NodeGraph.WIRE_CURVED) {
                    for ((l, _, c) in routes) {
                        val h = laneHandle(c) ?: continue
                        val s = toScreen(h)
                        val on = selLink?.same(l) == true
                        Box(
                            Modifier.offset { androidx.compose.ui.unit.IntOffset((s.x - 11 * density).roundToInt(), (s.y - 11 * density).roundToInt()) }.size(22.dp)
                                .pointerInput(l.from, l.out, l.to, l.input) {
                                    detectDragGestures(
                                        onDragStart = { selLink = l; laneDrag = l to h.x },
                                        onDragEnd = { laneDrag?.let { (ll, x) -> ed.setGraph(false) { g -> g.copy(links = g.links.map { if (it.same(ll)) it.copy(lane = x) else it }) } }; laneDrag = null },
                                        onDragCancel = { laneDrag = null },
                                    ) { ch, d -> ch.consume(); laneDrag = laneDrag?.let { it.first to it.second + d.x / (density * zoom) } }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.size(if (on) 14.dp else 11.dp).clip(CircleShape).background(if (on) YELLOW else MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .border(1.5.dp, YELLOW, CircleShape),
                            )
                        }
                    }
                }
                wire?.let { w ->
                    Canvas(Modifier.fillMaxSize()) {
                        val c = typeColor(w.type)
                        val (a, b) = if (w.src != null) w.anchor to w.end else w.end to w.anchor
                        drawWire(wireCorners(a, b, null, style), style, c, c, density * zoom, ::toScreen, null)
                    }
                }
                // floating: the modes (top left), fit and the panel's height (top right)
                Row(Modifier.align(Alignment.TopStart).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FloatButton(Icons.Filled.SelectAll, "Selection mode (Box / Lasso)", accent, mode == EdMode.SELECT) { mode = if (mode == EdMode.SELECT) EdMode.NORMAL else EdMode.SELECT; selLink = null }
                    FloatButton(Icons.Filled.Cable, "Connection mode (Adjust / Cut / Junction / Jumper)", YELLOW, mode == EdMode.CONNECT) { mode = if (mode == EdMode.CONNECT) EdMode.NORMAL else EdMode.CONNECT }
                }
                Row(Modifier.align(Alignment.TopEnd).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FloatButton(Icons.Filled.FitScreen, "Fit all", MaterialTheme.colorScheme.onSurface, false) { fit() }
                    FloatButton(Icons.Filled.Height, "Panel height", MaterialTheme.colorScheme.onSurface, false) {
                        heightFrac = when { heightFrac < 0.5f -> 0.58f; heightFrac < 0.7f -> 0.78f; else -> 0.42f }
                    }
                }
                rampFor?.let { id ->
                    if (graph.node(id) == null) { rampFor = null; return@let }
                    RampEditor(id, ed, m, onDone = { rampFor = null }, modifier = Modifier.align(Alignment.BottomCenter))
                }
            }
        }
    }
    addReq?.let { req ->
        AddNodeDialog(onPick = { def -> addNode(def, req); addReq = null }, onDismiss = { addReq = null; if (req.from != null) commit() })
    }
    exposeFor?.let { id ->
        val n = graph.node(id)
        if (n == null) { exposeFor = null; return@let }
        ExposeDialog(n, graph, ed, onDismiss = { exposeFor = null })
    }
    renameFor?.let { id ->
        val gr = graph.group(id)
        if (gr == null) { renameFor = null; return@let }
        RenameDialog(gr.name, onDone = { name -> renameFor = null; if (name != null && name.isNotBlank()) ed.setGraph(false) { g -> g.copy(groups = g.groups.map { if (it.id == id) it.copy(name = name.trim()) else it }) } })
    }
}

/** Asks a group's new name. */
@Composable
private fun RenameDialog(name: String, onDone: (String?) -> Unit) {
    var text by remember { mutableStateOf(name) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text("Rename group", fontSize = 16.sp) },
        text = { OutlinedTextField(text, { text = it }, singleLine = true, label = { Text("Name") }) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { onDone(text) }) { Text("OK") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { onDone(null) }) { Text("Cancel") } },
    )
}

/** Which values of node [n] show in the Effects tab: a switch per unlinked input. */
@Composable
private fun ExposeDialog(n: GNode, graph: NodeGraph, ed: NodeEd, onDismiss: () -> Unit) {
    val list = exposable(graph, n, ed::prop)
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Show in the Effects tab", fontSize = 16.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "${NodeLib.def(n.type)?.label ?: n.type}: these values become settings of the effect, next to Edit nodes (and can be animated and linked there).",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp),
                )
                if (list.isEmpty()) Text("Nothing to show: its inputs are linked or have no value of their own.", fontSize = 12.sp)
                for ((key, sp) in list) {
                    val (sock, part) = sp
                    val on = key in graph.exposed
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { ed.setGraph(false) { it.withExposed(key, !on) } }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(typeColor(sock.type)))
                        Text(sock.label + when (part) { 0 -> " X"; 1 -> " Y"; else -> "" }, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
                        androidx.compose.material3.Switch(on, { v -> ed.setGraph(false) { it.withExposed(key, v) } }, Modifier.scale(0.75f))
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

/** Asks the name to save a Node effect under (Prefabs › Node effects). */
@Composable
internal fun SaveNodesDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save node effect") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Saved under Prefabs › Node effects: the graph with all its values. Use it on any element.", fontSize = 12.sp)
                OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") })
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(enabled = name.isNotBlank(), onClick = { onSave(name) }) { Text("Save") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** A toolbar button in its action's color ([tint]: null = plain). */
@Composable
private fun ToolButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: Color?, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(width = 34.dp, height = 40.dp)) {
        Icon(icon, label, Modifier.size(19.dp), tint = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            tint != null -> tint
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        })
    }
}

/** A tool of the selection / connection mode: a pill, filled when chosen (with its name). */
@Composable
private fun ToolPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, color: Color? = null, onClick: () -> Unit) {
    val c = color ?: MaterialTheme.colorScheme.primary
    Row(
        Modifier.height(28.dp).clip(RoundedCornerShape(14.dp))
            .background(if (on) c else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.8f))
            .border(1.dp, if (on) c else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, label, Modifier.size(15.dp), tint = if (on) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.onSurfaceVariant)
        if (on) Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.padding(start = 3.dp))
    }
}

/** A round button floating over the canvas; [on] = its mode is on (filled). */
@Composable
private fun FloatButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, color: Color, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(32.dp).shadow(4.dp, CircleShape).clip(CircleShape)
            .background(if (on) color else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f))
            .border(1.dp, color.copy(alpha = if (on) 1f else 0.6f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(18.dp), tint = if (on) MaterialTheme.colorScheme.surfaceContainerLowest else color) }
}

/** Paste: tap = the newest (by the paste priority); hold = the priority. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PasteButton(enabled: Boolean, onPaste: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier.size(width = 34.dp, height = 40.dp).clip(CircleShape).combinedClickable(enabled = true, onClick = { if (enabled) onPaste() }, onLongClick = { open = true }),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.ContentPaste, "Paste (hold: what first)", Modifier.size(18.dp), tint = if (enabled) BLUE else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
            Box(Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 9.dp).size(5.dp).clip(CircleShape).background(BLUE))
        }
        DropdownMenu(open, { open = false }, modifier = Modifier.width(232.dp)) {
            Text("Paste priority (hold)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            for ((p, label) in listOf(NodeClipboard.Priority.AUTO to "Auto (the newest)", NodeClipboard.Priority.VALUES to "Prioritize latest Values", NodeClipboard.Priority.LINK to "Prioritize Node Out/In Connection")) {
                DropdownMenuItem(
                    text = { Text(label, fontSize = 12.sp, color = if (NodeClipboard.priority == p) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) },
                    trailingIcon = if (NodeClipboard.priority == p) ({ Icon(Icons.Filled.Check, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary) }) else null,
                    onClick = { NodeClipboard.priority = p; open = false },
                    modifier = Modifier.height(36.dp),
                )
            }
        }
    }
}

/** The toolbar's "…": the actions of what is selected, the clipboard and the paste priority. */
@Composable
private fun MoreActions(title: String?, actions: () -> List<NodeAction>, onPaste: (NodeClipboard.Entry) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ToolButton(Icons.Filled.MoreHoriz, "Node actions", null) { open = true }
        if (open) ActionsMenu(
            actions(), onDismiss = { open = false },
            header = {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Node actions", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (title != null) Text(title, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                }
            },
            footer = {
                ClipboardList(onPaste = { onPaste(it); open = false })
            },
        )
    }
}

/** What Copy put aside (tap Paste on one) and the paste priority. */
@Composable
private fun ClipboardList(onPaste: (NodeClipboard.Entry) -> Unit) {
    androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 4.dp))
    Text("Clipboard", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
    if (NodeClipboard.entries.isEmpty()) Text("Nothing copied yet", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
    for (e in NodeClipboard.entries) Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable { onPaste(e) }.padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(e.label, fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(if (e is NodeClipboard.Socket) "Link" else "Paste", fontSize = 11.sp, color = BLUE)
    }
    Text("Paste priority", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 2.dp))
    Row(Modifier.padding(horizontal = 12.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (p in NodeClipboard.Priority.entries) {
            val on = NodeClipboard.priority == p
            Text(
                p.label, fontSize = 11.sp, color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { NodeClipboard.priority = p }.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

/** The connection mode's "…": how wires are drawn, spacing them, the wire picked. */
@Composable
private fun WireActions(graph: NodeGraph, ed: NodeEd, onAutoSpace: () -> Unit, selLink: GLink?, onDisconnect: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ToolButton(Icons.Filled.MoreHoriz, "Wire actions", null) { open = true }
        if (open) ActionsMenu(
            listOf(
                NodeAction("Rounded orthogonal", Icons.Filled.Route, on = graph.lineStyle == NodeGraph.WIRE_ROUNDED) { ed.setGraph(false) { it.copy(lineStyle = NodeGraph.WIRE_ROUNDED) } },
                NodeAction("Curved bezier", Icons.Filled.Gesture, on = graph.lineStyle == NodeGraph.WIRE_CURVED) { ed.setGraph(false) { it.copy(lineStyle = NodeGraph.WIRE_CURVED) } },
                NodeAction("Straight", Icons.Filled.Polyline, on = graph.lineStyle == NodeGraph.WIRE_STRAIGHT) { ed.setGraph(false) { it.copy(lineStyle = NodeGraph.WIRE_STRAIGHT) } },
                NodeAction("Wire type colors", Icons.Filled.Palette, YELLOW, on = !graph.plainWires) { ed.setGraph(false) { it.copy(plainWires = !it.plainWires) } },
                NodeAction("Auto-space parallel wires", Icons.Filled.AlignHorizontalCenter) { onAutoSpace() },
                NodeAction("Reset the wires' lanes", Icons.Filled.Refresh) { ed.setGraph(false) { g -> g.copy(links = g.links.map { it.copy(lane = null) }) } },
                NodeAction("Disconnect selected", Icons.Filled.LinkOff, RED, enabled = selLink != null) { onDisconnect() },
            ),
            onDismiss = { open = false },
            header = { Text("Wire actions", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) },
        )
    }
}

/** The add menu: categories, a search, the nodes as tiles in two columns ("?" = what one does). */
@Composable
private fun AddNodeDialog(onPick: (NodeDef) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf(NodeCat.INPUT) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Add node", fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) { Icon(Icons.Filled.Close, "Close", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                OutlinedTextField(
                    query, { query = it }, placeholder = { Text("Search nodes") }, singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, null, Modifier.size(18.dp)) },
                    shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                )
                if (query.isBlank()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NodeCat.entries.filter { c -> NodeLib.all.any { it.cat == c && it.id != NodeLib.OUTPUT } }.forEach { c ->
                            val on = c == cat
                            val light = catLight(c)
                            val (icon, label) = catChip(c)
                            Row(
                                Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .border(if (on) 2.dp else 1.dp, if (on) light else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                    .clickable { cat = c }.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(icon, null, Modifier.size(16.dp), tint = light)
                                Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = light, modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                    }
                }
                // the Effect stack node waits for its stack editor (docs/node-effects.md R16b)
                val list = NodeLib.all.filter { it.id != NodeLib.OUTPUT && it.id != NodeLib.EFFECTS }.filter {
                    if (query.isBlank()) it.cat == cat else it.label.contains(query, true) || it.desc.contains(query, true)
                }
                if (list.isEmpty()) Text("No node matches.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                // sub-headings where a category has them (in their order of first use)
                val sections = if (query.isBlank()) list.groupBy { nodeSubgroup(it.id) }.toList() else listOf(null to list)
                LazyVerticalGrid(
                    GridCells.Fixed(2), Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for ((sub, nodes) in sections) {
                        if (sub != null) item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }, key = "h:$sub") {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                                Text(sub.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = catLight(cat))
                                Box(Modifier.padding(start = 6.dp).weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)))
                            }
                        }
                        items(nodes, key = { it.id }) { d -> AddNodeBox(d, showCat = query.isNotBlank()) { onPick(d) } }
                    }
                }
            }
        }
    }
}

/**
 * One node of the add menu: a tile washed in its category's color with the node's icon, name and
 * "?" (what it does), its inputs' and outputs' types as dots along its bottom edge.
 */
@Composable
private fun AddNodeBox(d: NodeDef, showCat: Boolean, onClick: () -> Unit) {
    val cat = Color(d.cat.color)
    val shape = RoundedCornerShape(10.dp)
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(Modifier.fillMaxWidth().height(62.dp)) {
        Row(
            Modifier.fillMaxSize().clip(shape)
                .background(Brush.linearGradient(0f to base, 0.38f to base, 1f to cat.copy(alpha = 0.28f), start = Offset(0f, 0f), end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)))
                .border(1.dp, cat.copy(alpha = 0.7f), shape)
                .clickable(onClick = onClick).padding(start = 10.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(nodeLook(d).icon, null, Modifier.size(24.dp), tint = lerp(nodeLook(d).color, Color.White, 0.25f))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(d.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, lineHeight = 15.sp, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (showCat) Text(catChip(d.cat).second, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            com.subspace.stickerlab.ui.common.InfoButton(d.desc)
        }
        // the sockets it has: inputs left, outputs right
        val ins = d.ins.filter { !it.hidden }.map { it.type }.distinct().take(4)
        val outs = d.outs.map { it.type }.distinct().take(4)
        Row(Modifier.align(Alignment.BottomStart).padding(start = 10.dp).offset(y = 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (t in ins) Box(Modifier.size(8.dp).clip(CircleShape).background(typeColor(t)).border(1.dp, MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape))
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(end = 10.dp).offset(y = 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (t in outs) Box(Modifier.size(8.dp).clip(CircleShape).background(typeColor(t)).border(1.dp, MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape))
        }
    }
}

/** The editor overlay of the editor screen: provides [LocalNodeEditor] to [content] and shows the panel when opened. */
@Composable
internal fun NodeEditorHost(
    doc: AnimDoc,
    selectedId: String?,
    set: (elId: String, modId: String, VisualMod, Boolean) -> Unit,
    commit: () -> Unit,
    onColor: ColorOpener,
    open: Pair<String, String>?,
    onOpen: (Pair<String, String>?) -> Unit,
    modifier: Modifier = Modifier,
    onSave: (Pair<String, String>) -> Unit = {},
) {
    val (elId, modId) = open ?: return
    val mod = doc.element(elId)?.mods?.firstOrNull { it.id == modId && it.type == com.subspace.stickerlab.data.ModType.NODE_FX }
    if (mod == null || selectedId != elId) { LaunchedEffect(Unit) { onOpen(null) }; return }
    NodeEditorPanel(mod, elId, doc, { nm, live -> set(elId, modId, nm, live) }, commit, onColor, onClose = { onOpen(null) }, onSave = { onSave(elId to modId) }, modifier = modifier)
}

/** Provides [LocalNodeEditor] (see [NodeEditorHost]). */
@Composable
internal fun ProvideNodeEditor(onOpen: (Pair<String, String>) -> Unit, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNodeEditor provides { el, mod -> onOpen(el to mod) }, content = content)
}
