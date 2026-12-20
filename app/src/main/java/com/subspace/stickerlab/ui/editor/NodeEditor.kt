package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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

/** A wire being dragged: from output [out] of [node] (or, [reverse], from its input [out]) to [end] (canvas dp). */
private data class Wire(val node: String, val out: String, val end: Offset, val reverse: Boolean = false)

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

/**
 * The node editor of [m] (a Node effect of element [elId]) as a panel over the bottom of the
 * screen. [set] = the effect changed (live = more is coming; [commit] makes it one undo step).
 */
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
        NodeEd({ cur }, elId, doc, { live, f -> val c = cur; set(f(c, c.graph ?: NodeDefaults.graph), live) }, commit, onColor)
    }
    val errors = remember(graph, m.params) { runCatching { NodePlans.of(graph, m).errors }.getOrElse { mapOf("graph" to (it.message ?: "error")) } }
    val loops = remember(graph) { NodeCompiler.loopLinks(graph) }
    val density = LocalDensity.current.density

    var selected by remember { mutableStateOf<String?>(null) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var zoom by remember { mutableFloatStateOf(0.85f) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var fitted by remember { mutableStateOf(false) }
    var wire by remember { mutableStateOf<Wire?>(null) }
    var moving by remember { mutableStateOf<Pair<String, Offset>?>(null) }
    var addReq by remember { mutableStateOf<AddReq?>(null) }
    var rampFor by remember { mutableStateOf<String?>(null) }
    var exposeFor by remember { mutableStateOf<String?>(null) }

    fun toScreen(w: Offset) = Offset(w.x * density * zoom + pan.x, w.y * density * zoom + pan.y)
    fun toWorld(s: Offset) = Offset((s.x - pan.x) / (density * zoom), (s.y - pan.y) / (density * zoom))
    fun layoutOf(n: GNode): NodeLayout {
        val mv = moving
        val nn = if (mv != null && mv.first == n.id) n.copy(x = n.x + mv.second.x, y = n.y + mv.second.y) else n
        return NodeLayout.of(nn, ed::prop)
    }

    fun fit() {
        val g = ed.graph()
        if (g.nodes.isEmpty() || size.width == 0) return
        val ls = g.nodes.map { layoutOf(it) }
        val x0 = ls.minOf { it.n.x } - 24f; val y0 = ls.minOf { it.n.y } - 24f
        val x1 = ls.maxOf { it.n.x + it.w } + 24f; val y1 = ls.maxOf { it.n.y + it.h } + 24f
        val z = min(size.width / ((x1 - x0) * density), size.height / ((y1 - y0) * density)).coerceIn(0.3f, 1.2f)
        zoom = z
        pan = Offset((size.width - (x1 - x0) * density * z) / 2f - x0 * density * z, (size.height - (y1 - y0) * density * z) / 2f - y0 * density * z)
    }
    LaunchedEffect(size) { if (!fitted && size.width > 0) { fit(); fitted = true } }

    /** Ends a wire: linked to the socket under its end, or (an output's wire on nothing) the add menu there. */
    fun drop(w: Wire) {
        val g = ed.graph()
        val reach = 26f / zoom
        if (!w.reverse) {
            val hit = g.nodes.filter { it.id != w.node }.flatMap { n -> layoutOf(n).let { l -> l.ins.mapNotNull { s -> l.inPos(s.key)?.let { Triple(n.id, s.key, it) } } } }
                .minByOrNull { (it.third - w.end).getDistance() }?.takeIf { (it.third - w.end).getDistance() <= reach }
            if (hit != null) ed.setGraph(true) { it.withLink(GLink(w.node, w.out, hit.first, hit.second)) }
            else addReq = AddReq(w.end, w.node to w.out)
        } else {
            val hit = g.nodes.filter { it.id != w.node }.flatMap { n -> layoutOf(n).let { l -> l.outs.mapNotNull { s -> l.outPos(s.key)?.let { Triple(n.id, s.key, it) } } } }
                .minByOrNull { (it.third - w.end).getDistance() }?.takeIf { (it.third - w.end).getDistance() <= reach }
            if (hit != null) ed.setGraph(true) { it.withLink(GLink(hit.first, hit.second, w.node, w.out)) }
        }
        commit()
    }

    /**
     * Tapped output [out] of node [id]: the Preview node moves next to it (made if there is none),
     * is linked from it and shown; tapped again while shown: the preview is switched off.
     */
    fun viewOutput(id: String, out: String) {
        val g0 = ed.graph()
        val src = g0.node(id) ?: return
        val v0 = g0.nodes.firstOrNull { it.type == NodeLib.VIEWER }
        val cur = v0?.let { g0.linkInto(it.id, "in") }
        if (v0 != null && g0.view == v0.id && cur?.from == id && cur.out == out) {
            ed.setGraph(false) { it.copy(view = null) }
            return
        }
        val p = layoutOf(src).outPos(out) ?: Offset(src.x + 176f, src.y)
        // its input level with the output, a short wire away
        val at = Offset(p.x + 36f, p.y - NodeLayout.HEAD - NodeLayout.ROW / 2)
        ed.setGraph(false) { g ->
            val vid = v0?.id ?: g.newId()
            val nodes = if (v0 == null) g.nodes + GNode(vid, NodeLib.VIEWER, at.x, at.y)
            else g.nodes.map { if (it.id == vid) it.copy(x = at.x, y = at.y, collapsed = false, muted = false) else it }
            g.copy(nodes = nodes).withLink(GLink(id, out, vid, "in")).copy(view = vid)
        }
    }

    fun addNode(def: NodeDef, req: AddReq) {
        ed.setGraph(false) { g ->
            val id = g.newId()
            var ng = g.copy(nodes = g.nodes + GNode(id, def.id, req.at.x, req.at.y))
            req.from?.let { (from, out) ->
                val t = NodeCompiler.outType(g, from, out)
                val ins = def.ins.filter { !it.hidden }
                val target = ins.firstOrNull { it.type == t } ?: (if (t == ST.IMAGE) null else ins.firstOrNull { it.type != ST.IMAGE }) ?: ins.firstOrNull()
                if (target != null) ng = ng.withLink(GLink(from, out, id, target.key))
            }
            selected = id
            ng
        }
    }

    Surface(
        modifier.fillMaxWidth().fillMaxHeight(0.58f),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        tonalElevation = 4.dp, shadowElevation = 12.dp,
    ) {
        Column {
            // ---- toolbar ----
            val sel = selected?.let { graph.node(it) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp).height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Nodes", fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp, end = 4.dp))
                Spacer(Modifier.weight(1f))
                Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                ToolButton(Icons.Filled.Add, "Add a node") {
                    addReq = AddReq(toWorld(Offset(size.width / 2f, size.height / 3f)))
                }
                ToolButton(Icons.Filled.ContentCopy, "Duplicate", enabled = sel != null && sel.type != NodeLib.OUTPUT) {
                    val s = sel ?: return@ToolButton
                    ed.change(false) { mm, g ->
                        val id = g.newId()
                        val pre = "${s.id}."
                        val np = mm.params.filterKeys { it.startsWith(pre) }.mapKeys { "$id.${it.key.removePrefix(pre)}" }
                        val nc = mm.colors.filterKeys { it.startsWith(pre) }.mapKeys { "$id.${it.key.removePrefix(pre)}" }
                        selected = id
                        mm.copy(
                            graph = g.copy(nodes = g.nodes + s.copy(id = id, x = s.x + 28f, y = s.y + 28f), links = g.links + g.links.filter { it.to == s.id }.map { it.copy(to = id) }),
                            params = mm.params + np, colors = mm.colors + nc,
                        )
                    }
                }
                ToolButton(Icons.Filled.Delete, "Delete", enabled = sel != null && sel.type != NodeLib.OUTPUT) {
                    val s = sel ?: return@ToolButton
                    ed.change(false) { mm, g -> NodeGraph.dropValues(mm, s.id).copy(graph = g.without(s.id)) }
                    selected = null
                }
                ToolButton(Icons.Filled.Block, if (sel?.muted == true) "Unmute" else "Mute (pass the first input through)", enabled = sel != null && sel.type != NodeLib.OUTPUT, on = sel?.muted == true) {
                    val s = sel ?: return@ToolButton
                    ed.setGraph(false) { g -> g.copy(nodes = g.nodes.map { if (it.id == s.id) it.copy(muted = !it.muted) else it }) }
                }
                ToolButton(Icons.Filled.Visibility, "Preview this node alone (tap again: the Output)", enabled = sel != null || graph.view != null, on = graph.view != null) {
                    ed.setGraph(false) { g -> g.copy(view = if (g.view != null && (sel == null || g.view == sel.id)) null else sel?.id?.takeIf { s -> g.node(s)?.type != NodeLib.OUTPUT }) }
                }
                ToolButton(Icons.Filled.PushPin, "Expose: show values of this node in the Effects tab", enabled = sel != null && exposable(graph, sel, ed::prop).isNotEmpty(), on = sel != null && graph.exposed.any { it.startsWith("${sel.id}.") }) {
                    exposeFor = sel?.id
                }
                ToolButton(Icons.Filled.BookmarkAdd, "Save as a prefab (Prefabs › Node effects)") { onSave() }
                ToolButton(Icons.Filled.FitScreen, "Fit all") { fit() }
                ToolButton(Icons.Filled.Close, "Close") { onClose() }
                }
            }
            val errorText = errors.entries.firstOrNull()?.let { (id, msg) -> (graph.node(id)?.let { NodeLib.def(it.type)?.label } ?: "Graph") + ": " + msg }
            when {
                errorText != null -> Text(errorText, fontSize = 11.sp, color = MaterialTheme.colorScheme.error, maxLines = 2, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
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
            Box(
                Modifier.weight(1f).fillMaxWidth().clipToBounds().background(bg)
                    .onSizeChanged { size = it }
                    .pointerInput(Unit) {
                        detectTransformGestures { c, p, z, _ ->
                            val nz = (zoom * z).coerceIn(0.3f, 2f)
                            pan = c - (c - pan) * (nz / zoom) + p
                            zoom = nz
                        }
                    }
                    .pointerInput(Unit) { detectTapGestures(onTap = { selected = null }, onDoubleTap = { addReq = AddReq(toWorld(it)) }) },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    // the dot grid, moving with the canvas
                    val step = 24f * density * zoom
                    if (step > 6f) {
                        var x = pan.x % step; while (x < this.size.width) {
                            var y = pan.y % step; while (y < this.size.height) { drawCircle(dot, 1.2f * density, Offset(x, y)); y += step }
                            x += step
                        }
                    }
                    for (l in graph.links) {
                        val a = graph.node(l.from)?.let { layoutOf(it).outPos(l.out) } ?: continue
                        val bn = graph.node(l.to) ?: continue
                        val b = layoutOf(bn).inPos(l.input) ?: continue
                        val from = typeColor(NodeCompiler.outType(graph, l.from, l.out))
                        val to = NodeLib.def(bn.type)?.input(l.input)?.type?.let { if (it == ST.ANY) null else typeColor(it) } ?: from
                        val bad = l in loops || l.to in errors
                        wireLine(toScreen(a), toScreen(b), if (bad) Color(0xFFE5484D) else from, if (bad) Color(0xFFE5484D) else to, density * zoom)
                    }
                }
                for (n in graph.nodes) key(n.id) {
                    val lay = layoutOf(n)
                    NodeCard(
                        lay, ed, m, toScreen(Offset(lay.n.x, lay.n.y)), zoom, selected == n.id, errors[n.id],
                        linked = graph.links.filter { it.to == n.id }.map { it.input }.toSet(),
                        onSelect = { selected = n.id },
                        onMove = { d -> selected = n.id; moving = n.id to ((moving?.takeIf { it.first == n.id }?.second ?: Offset.Zero) + d) },
                        onMoveEnd = {
                            moving?.let { (id, off) -> ed.setGraph(false) { g -> g.copy(nodes = g.nodes.map { if (it.id == id) it.copy(x = it.x + off.x, y = it.y + off.y) else it }) } }
                            moving = null
                        },
                        onWireStart = { key, input ->
                            selected = n.id
                            if (!input) wire = Wire(n.id, key, lay.outPos(key) ?: Offset(lay.n.x, lay.n.y))
                            else {
                                val l = ed.graph().linkInto(n.id, key)
                                if (l != null) {
                                    // pick the wire up (Blender): from its output, this input let go
                                    ed.setGraph(true) { g -> g.copy(links = g.links - l) }
                                    wire = Wire(l.from, l.out, lay.inPos(key) ?: Offset(lay.n.x, lay.n.y))
                                } else wire = Wire(n.id, key, lay.inPos(key) ?: Offset(lay.n.x, lay.n.y), reverse = true)
                            }
                        },
                        onWireMove = { d -> wire = wire?.let { it.copy(end = it.end + d) } },
                        onWireEnd = { wire?.let { drop(it) }; wire = null },
                        onRamp = { rampFor = n.id },
                        onOutTap = { key -> viewOutput(n.id, key) },
                    )
                }
                wire?.let { w ->
                    Canvas(Modifier.fillMaxSize()) {
                        val g = ed.graph()
                        val n = g.node(w.node) ?: return@Canvas
                        val l = layoutOf(n)
                        val c = typeColor(if (w.reverse) NodeLib.def(n.type)?.input(w.out)?.type ?: ST.FLOAT else NodeCompiler.outType(g, w.node, w.out))
                        if (!w.reverse) wireLine(toScreen(l.outPos(w.out) ?: return@Canvas), toScreen(w.end), c, c, density * zoom)
                        else wireLine(toScreen(w.end), toScreen(l.inPos(w.out) ?: return@Canvas), c, c, density * zoom)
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

@Composable
private fun ToolButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean = true, on: Boolean = false, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(38.dp)) {
        Icon(icon, label, Modifier.size(20.dp), tint = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            on -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        })
    }
}

/** A wire from [a] to [b] (screen px) as Blender draws them: leaving and entering sideways. */
private fun DrawScope.wireLine(a: Offset, b: Offset, from: Color, to: Color, scale: Float) {
    val dx = max(40f * scale, abs(b.x - a.x) * 0.5f)
    val p = Path().apply { moveTo(a.x, a.y); cubicTo(a.x + dx, a.y, b.x - dx, b.y, b.x, b.y) }
    val brush = if (from == to) Brush.linearGradient(listOf(from, from)) else Brush.linearGradient(listOf(from, to), start = a, end = b)
    drawPath(p, Color.Black.copy(alpha = 0.35f), style = Stroke(width = 4.5f * scale))
    drawPath(p, brush, style = Stroke(width = 2.5f * scale))
}

/** The add menu: categories, a search, the nodes as boxes in two columns ("?" = what one does). */
@Composable
private fun AddNodeDialog(onPick: (NodeDef) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf(NodeCat.INPUT) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Add node", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                OutlinedTextField(query, { query = it }, placeholder = { Text("Search nodes") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
                if (query.isBlank()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NodeCat.entries.filter { c -> NodeLib.all.any { it.cat == c && it.id != NodeLib.OUTPUT } }.forEach { c ->
                            val on = c == cat
                            Text(
                                c.label, fontSize = 12.sp,
                                color = if (on) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) Color(c.color) else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { cat = c }.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
                // the Effect stack node waits for its stack editor (docs/node-effects.md R16b)
                val list = NodeLib.all.filter { it.id != NodeLib.OUTPUT && it.id != NodeLib.EFFECTS }.filter {
                    if (query.isBlank()) it.cat == cat else it.label.contains(query, true) || it.desc.contains(query, true)
                }
                if (list.isEmpty()) Text("No node matches.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                LazyVerticalGrid(
                    GridCells.Fixed(2), Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(list, key = { it.id }) { d -> AddNodeBox(d, showCat = query.isNotBlank()) { onPick(d) } }
                }
            }
        }
    }
}

/** One node of the add menu: a small card in its category's color with the node's icon, "?" for what it does. */
@Composable
private fun AddNodeBox(d: NodeDef, showCat: Boolean, onClick: () -> Unit) {
    val cat = Color(d.cat.color)
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier.fillMaxWidth().height(62.dp).clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, cat.copy(alpha = 0.7f), shape)
            .clickable(onClick = onClick),
    ) {
        // the header strip, as on the node itself
        Box(Modifier.fillMaxWidth().height(6.dp).background(cat))
        Row(Modifier.fillMaxSize().padding(start = 8.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            NodeBadge(d, 30.dp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(d.label, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2, lineHeight = 15.sp, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (showCat) Text(d.cat.label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            com.subspace.stickerlab.ui.common.InfoButton(d.desc)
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
