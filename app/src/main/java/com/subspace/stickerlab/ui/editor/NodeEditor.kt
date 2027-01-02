package com.subspace.stickerlab.ui.editor

import androidx.compose.material.icons.filled.AccountTree
import com.subspace.stickerlab.ui.common.EditorButton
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
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Commit
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Polyline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.VerticalSplit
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
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.automirrored.filled.Input
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.drawBehind
import com.subspace.stickerlab.anim.Implicit
import com.subspace.stickerlab.anim.Sock
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.stepOf
import com.subspace.stickerlab.ui.common.navTab
import com.subspace.stickerlab.ui.common.HueRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.subspace.stickerlab.data.NodeSides
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * The node editor of the Node effect (docs/node-effects.md §2): a panel over the bottom of the
 * editor (the preview stays visible above it) with the graph on a canvas that pans and zooms.
 * Every change goes through the effect ([Effect]): live while a finger moves, one undo step
 * when it lifts. Node cards are in NodeCards.kt.
 */

/** Gives a grab write another name in the whole scene, with the nodes that read it; provided by the editor screen. */
val LocalGrabRename = compositionLocalOf<((old: String, new: String) -> Unit)?> { null }

/** Opens the node editor of effect (element id, effect id); provided by the editor screen. */
val LocalNodeEditor = compositionLocalOf<((elId: String, modId: String) -> Unit)?> { null }

/** The add menu: where the new node goes (canvas dp) and the output it is linked from (dropped wire). */
/** The actions hover panel: its title, its actions (read while it shows), the clipboard under them. */
private class ActionReq(val title: String?, val actions: () -> List<NodeAction>, val clipboard: Boolean = false, val from: androidx.compose.ui.geometry.Rect? = null)

/** Where to add a node; [wire]: the selected wire the node goes into (if it can). */
private data class AddReq(val at: Offset, val from: Pair<String, String>? = null, val into: Pair<String, String>? = null, val wire: GLink? = null)

internal fun typeColor(t: ST): Color = when (t) {
    ST.FLOAT -> Color(0xFFA1A1A1)
    ST.VECTOR -> Color(0xFF7B6BE0)
    ST.COLOR -> Color(0xFFD9C83A)
    ST.IMAGE -> Color(0xFF2EC4B6)
    ST.ANY -> Color(0xFFBDBDBD)
    ST.MATRIX -> Color(0xFFE07BC8)
}

/** What the node cards need from the editor. */
internal class NodeEd(
    val mod: () -> Effect,
    val elId: String,
    val doc: AnimDoc,
    val change: (live: Boolean, f: (Effect, NodeGraph) -> Effect) -> Unit,
    val commit: () -> Unit,
    val onColor: ColorOpener,
) {
    fun graph() = mod().graph ?: NodeDefaults.graph
    fun prop(node: String, key: String) = NodePlans.prop(mod(), node, key)
    /** [live]: dragged, in the steps set for it, if any. */
    fun setParam(key: String, v: Float, live: Boolean) {
        val path = Props.modParam(elId, mod().id, key)
        val x = if (!live) v else doc.stepOf(path)?.let { step ->
            val r = doc.ranges.lastOrNull { it.path == path }
            com.subspace.stickerlab.data.Steps.fit(v, step, false, r?.min ?: -Float.MAX_VALUE, r?.max ?: Float.MAX_VALUE)
        } ?: v
        change(live) { m, g -> m.copy(graph = g, params = m.params + (key to x)) }
    }
    fun setColor(key: String, v: Int, live: Boolean) = change(live) { m, g -> m.copy(graph = g, colors = m.colors + (key to v)) }
    fun setGraph(live: Boolean, f: (NodeGraph) -> NodeGraph) = change(live) { m, g -> m.copy(graph = f(g)) }
}

/**
 * The "Nodes" part of a Node effect's settings: the button to the editor, a summary, and the
 * values exposed from the graph ([NodeGraph.exposed]) as the effect's own settings.
 */
@Composable
internal fun NodeMenu(m: Effect, elId: String, doc: AnimDoc, set: (Effect, Boolean) -> Unit, commit: () -> Unit, onColor: ColorOpener) {
    val g = m.graph ?: NodeDefaults.graph
    val errors = remember(g, m.params) { runCatching { NodePlans.of(g, m).errors }.getOrElse { emptyMap() } }
    val open = LocalNodeEditor.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        EditorButton("Edit nodes", Icons.Filled.AccountTree, enabled = open != null) { open?.invoke(elId, m.id) }
        Column(Modifier.weight(1f)) {
            Text("${g.nodes.size} nodes · ${g.links.size} links", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (errors.isNotEmpty()) Text("${errors.size} to fix: ${errors.values.first()}", fontSize = 11.sp, color = MaterialTheme.colorScheme.error, maxLines = 1)
        }
    }
    // settings of the stacked effects
    for (pin in g.exposed.mapNotNull { StackInput.parse(it) }) {
        val fx = m.inner(pin.fx) ?: continue
        val label = "${fx.title}: "
        fun put(nm: Effect, live: Boolean) = set(m.updateInner(fx.id) { nm }, live)
        if (pin.color) {
            val cs = fx.spec.colors.firstOrNull { it.key == pin.param } ?: continue
            val path = Props.modColor(elId, fx.id, cs.key)
            HueRow(
                label + cs.label, fx.c(cs.key), { v -> put(fx.copy(colors = fx.colors + (cs.key to v)), true) }, commit,
                onCustom = { onColor(label + cs.label, path, PATTERN_COLORS) }, propPath = path,
            )
        } else {
            val ps = fx.spec.param(pin.param) ?: continue
            ParamControl(ps.copy(label = label + ps.label), fx.p(ps.key), { v -> put(fx.copy(params = fx.params + (ps.key to v)), true) }, commit, Props.modParam(elId, fx.id, ps.key))
        }
    }
    // what its Source and Setting value nodes are from
    val refs = g.exposed.mapNotNull { k -> com.subspace.stickerlab.anim.SourceNodes.ofInput(k)?.let(g::node) }
    for (n in refs) androidx.compose.runtime.key(n.id) { NodeSourceInput(n, m, elId, doc, set, commit) }
    val fields = remember(g) { exposedFields(g) }
    for (f in fields) {
        when (f.sock.type) {
            ST.COLOR -> {
                val path = Props.modColor(elId, m.id, f.key)
                HueRow(
                    f.label, m.colors[f.key] ?: f.sock.defColor, { v -> set(m.copy(colors = m.colors + (f.key to v)), true) }, commit,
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
    if (fields.isEmpty() && refs.isEmpty() && g.exposed.none { StackInput.parse(it) != null } && g.nodes.size > 1) Text(
        "Values of the nodes can show here: tap a value, then Input.", fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
    )
}

/** A value of the graph shown in the Effects tab: effect value [key] of input [sock] of [node] (a vector's part: [part] 0 / 1). */
internal class ExposedField(val key: String, val node: GNode, val sock: Sock, val part: Int, val label: String) {
    val def get() = sock.def.getOrElse(part.coerceAtLeast(0)) { 0f }
}

/** A setting of an effect marked as Input in an Effects node, among [NodeGraph.exposed]. */
internal object StackInput {
    fun key(fx: String, param: String, color: Boolean) = "${if (color) "fxc" else "fx"}~$fx~$param"

    class Ref(val fx: String, val param: String, val color: Boolean)

    fun parse(key: String): Ref? {
        val p = key.split('~')
        return if (p.size == 3 && (p[0] == "fx" || p[0] == "fxc")) Ref(p[1], p[2], p[0] == "fxc") else null
    }
}

/** The values a node can expose: its unlinked inputs with a value of their own (vectors by part). */
internal fun exposable(g: NodeGraph, n: GNode, prop: (String, String) -> Int): List<Pair<String, Pair<Sock, Int>>> {
    val def = NodeLib.of(n) ?: return emptyList()
    return def.visibleInputs { k -> prop(n.id, k) }.filter { g.linkInto(n.id, it.key) == null }.flatMap { s ->
        val k = NodeGraph.key(n.id, s.key)
        when {
            s.type == ST.FLOAT -> listOf(k to (s to -1))
            s.type == ST.VECTOR && s.implicit == Implicit.NONE -> VEC_PARTS.take(com.subspace.stickerlab.anim.NodeWidths.set(n, s.key)).mapIndexed { i, p -> "$k.$p" to (s to i) }
            s.type == ST.COLOR && s.implicit != Implicit.ELEMENT_COLOR -> listOf(k to (s to -1))
            else -> emptyList()
        }
    }
}

/** The exposed values of [g] that are still there (their node and input, unlinked), labelled. */
internal fun exposedFields(g: NodeGraph): List<ExposedField> {
    val raw = g.exposed.mapNotNull { key ->
        val n = g.node(key.substringBefore('.')) ?: return@mapNotNull null
        val def = NodeLib.of(n) ?: return@mapNotNull null
        val rest = key.substringAfter('.')
        val (sk, part) = when {
            rest.endsWith(".x") -> rest.dropLast(2) to 0
            rest.endsWith(".y") -> rest.dropLast(2) to 1
            rest.endsWith(".z") -> rest.dropLast(2) to 2
            rest.endsWith(".w") -> rest.dropLast(2) to 3
            else -> rest to -1
        }
        val s = def.input(sk) ?: return@mapNotNull null
        if (g.linkInto(n.id, sk) != null) return@mapNotNull null
        Triple(key, n, s to part)
    }
    // the input's name; the node's in front where two have the same
    fun base(t: Triple<String, GNode, Pair<Sock, Int>>) = t.third.first.label + when (t.third.second) { 0 -> " X"; 1 -> " Y"; 2 -> " Z"; 3 -> " W"; else -> "" }
    val counts = raw.groupingBy { base(it) }.eachCount()
    return raw.map { t ->
        val b = base(t)
        ExposedField(t.first, t.second, t.third.first, t.third.second, if ((counts[b] ?: 0) > 1) "${NodeLib.def(t.second.type)?.label}: $b" else b)
    }
}

/** A slider for [f]: the input's own range, or (an open one) a range around its value ([NodeValues.spec]). */
private fun exposedSpec(m: Effect, f: ExposedField, v: Float): ParamSpec =
    com.subspace.stickerlab.anim.NodeValues.spec(m, f.key, v, f.label) ?: ParamSpec(f.key, f.label, -1f, 1f, f.def)

/**
 * The Node effect value at property path [path] that can show in the Effects tab ([NodeGraph.exposed]):
 * (element, effect, value key), or null (not a node's value, or one that cannot: linked, implicit).
 */
internal fun nodeExposable(doc: AnimDoc, path: String): Triple<String, String, String>? {
    val p = path.split('/')
    if (p.size != 5 || p[0] != "e" || (p[2] != "x" && p[2] != "xc")) return null
    val mods = doc.element(p[1])?.mods?.filter { it.type == com.subspace.stickerlab.data.EffectType.NODE_FX } ?: return null
    val m = mods.firstOrNull { it.id == p[3] } ?: return mods.firstNotNullOfOrNull { fxm ->
        // a setting of an effect inside one of its Effects nodes
        val fx = fxm.inner(p[3]) ?: return@firstNotNullOfOrNull null
        val known = if (p[2] == "x") fx.spec.param(p[4]) != null else fx.spec.colors.any { it.key == p[4] }
        if (known) Triple(p[1], fxm.id, StackInput.key(p[3], p[4], color = p[2] == "xc")) else null
    }
    val g = m.graph ?: NodeDefaults.graph
    val key = p[4]
    val n = g.node(key.substringBefore('.')) ?: return null
    if (exposable(g, n) { nn, k -> NodePlans.prop(m, nn, k) }.none { it.first == key }) return null
    return Triple(p[1], p[3], key)
}

/** The editor's modes (the floating buttons): moving and editing, picking many, working on wires. */
private enum class EdMode { NORMAL, SELECT, CONNECT }
private enum class SelTool { BOX, LASSO }
private enum class ConnTool(val label: String) {
    /** Drag a wire's handle to move its lane, tap a wire to pick it. */
    ADJUST("Adjust"),
    /** Drag across wires. */
    CUT("Cut"),
    /** Drag across wires of one output to join them in a junction. */
    JUNCTION("Junction"),
    /** Drag across wires to make them wireless (Jump in / out). */
    JUMPER("Jumper"),
}

/** A wire being dragged: from [src] (to the finger) or, reversed, to [dst] (from the finger); [anchor] = the socket it started at. */
private data class WireDrag(val src: Src?, val dst: Dst?, val anchor: Offset, val end: Offset, val type: ST, val fresh: Boolean = true)

/** What a held wire would connect to if it were let go now: from [src] to [dst], one of them the wire's own end; [at] = the socket it goes to. */
private class WireTarget(val src: Src, val dst: Dst, val at: Offset?)

/** Marks the field a held wire would go to. */
internal val WIRE_OVER = Color(0xFF22C55E)

/** The colors of the actions, by what they do ([NodeAction]; the effects' popup uses them too): links / adding, copies, deletes. */
internal val ACT_LINK = Color(0xFF3F9A5A)
internal val ACT_COPY = Color(0xFF60A5FA)
internal val ACT_DELETE = Color(0xFFEF5350)
private val GREEN = ACT_LINK
/** The canvas's dot grid (dp): node sockets snap to it ([NodeLayout.ROW] apart, so a card's rows line up). */
private const val GRID = 24f
/** How near the canvas's edge (dp) a held wire scrolls the view, and how fast at the edge (dp per second). */
private const val AUTO_SCROLL_EDGE = 48f
/** How long (ms) a wire is held over a card before its big sockets come up. */
private const val HOLD_FIELDS_MS = 450L
private const val AUTO_SCROLL_SPEED = 700f
/** Marks a socket key as the extra socket ([GNode.ports]: top input / bottom output). */
internal const val ALT = "^"
private val BLUE = ACT_COPY
private val RED = ACT_DELETE
private val YELLOW = Color(0xFFFACC15)

/**
 * The node editor of [m] (a Node effect of element [elId]) as a panel over the bottom of the
 * screen. [set] = the effect changed (live = more is coming; [commit] makes it one undo step).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun NodeEditor(
    m: Effect,
    elId: String,
    doc: AnimDoc,
    set: (Effect, Boolean) -> Unit,
    commit: () -> Unit,
    onColor: ColorOpener,
    onClose: () -> Unit,
    onSave: () -> Unit = {},
    modifier: Modifier = Modifier,
    /** Set = docked at this height (under the timeline); [dockResize] is then the grip's drag. */
    dockHeight: androidx.compose.ui.unit.Dp? = null,
    dockResize: Modifier = Modifier,
    thumbs: com.subspace.stickerlab.ui.editor.NodeThumbView = com.subspace.stickerlab.ui.editor.NodeThumbView(),
    onThumbs: ((selected: String?) -> Unit)? = null,
    outRanges: androidx.compose.runtime.State<Pair<String, Map<String, String>>?>? = null,
    onOutRanges: (node: String?) -> Unit = {},
    /** Where the panel's top is (root px), as it is dragged. */
    onTop: (Float) -> Unit = {},
    /** The node shown in the side preview (the upper screen split: the scene left, the node right); null = none of this effect. */
    sideNode: String? = null,
    /** The side preview switched to node (id) or off (null). */
    onSideNode: (String?) -> Unit = {},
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
    /** The socket picked by a tap on its dot (Copy takes it, Paste links to it). */
    var selSock by remember { mutableStateOf<SockRef?>(null) }
    /** The node previewed last (the toolbar's preview toggle turns it back on). */
    var lastView by remember { mutableStateOf<String?>(null) }
    /** The actions hover panel (a card's "…" or the toolbar's): over the node editor, as the Effects' menus. */
    var actionReq by remember { mutableStateOf<ActionReq?>(null) }
    val actionPanel: (String?, () -> List<NodeAction>, Boolean) -> Unit = { t, a, c -> actionReq = ActionReq(t, a, c) }
    /** The small variant of a card's panel. */
    var popupReq by remember { mutableStateOf<ActionReq?>(null) }
    val nodePopup: (String?, androidx.compose.ui.geometry.Rect?, () -> List<NodeAction>) -> Unit = { t, from, a -> popupReq = ActionReq(t, a, from = from) }
    var stroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    // landscape: on the right, as tall as the screen; the grip sets its width
    val landscape = LocalLandscape.current
    var pan by remember { mutableStateOf(Offset.Zero) }
    var zoom by remember { mutableFloatStateOf(0.85f) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    /** The canvas's top left on screen (root px). */
    var canvasRoot by remember { mutableStateOf(Offset.Zero) }
    var fitted by remember { mutableStateOf<String?>("-") }
    var wire by remember { mutableStateOf<WireDrag?>(null) }
    var moving by remember { mutableStateOf<Pair<Set<String>, Offset>?>(null) }
    var laneDrag by remember { mutableStateOf<Pair<GLink, Float>?>(null) }
    var addReq by remember { mutableStateOf<AddReq?>(null) }
    var rampFor by remember { mutableStateOf<String?>(null) }
    // the Source or Setting value node whose source is being picked
    var sourceFor by remember { mutableStateOf<String?>(null) }
    var exposeFor by remember { mutableStateOf<String?>(null) }
    var renameFor by remember { mutableStateOf<String?>(null) }
    var nameNodeFor by remember { mutableStateOf<String?>(null) }
    /** Items to delete once it is answered whether the junctions among them keep their wires joined. */
    var deleteAsk by remember { mutableStateOf<Set<String>?>(null) }
    /** A node to inset into the wire tapped next (its "…" › Inset). */
    var insetFor by remember { mutableStateOf<String?>(null) }

    // the nodes' pictures: drawn again when the effect or the selection changes (the view model keeps what did not)
    val selOne = selection.singleOrNull()?.takeIf { graph.node(it) != null }
    val elNow = doc.element(elId)
    // the side preview replaces the pictures over the cards (none drawn meanwhile) and shows the node selected
    val sideActive = sideNode != null
    if (onThumbs != null) LaunchedEffect(m, selOne, elNow, sideActive) { if (!sideActive) onThumbs(selOne) }
    LaunchedEffect(selOne, sideActive) {
        val n = selOne?.let { graph.node(it) } ?: return@LaunchedEffect
        if (sideActive && n.id != sideNode && (n.type == NodeLib.OUTPUT || NodeLib.of(n)?.outs?.isNotEmpty() == true)) onSideNode(n.id)
    }

    // the canvas's own switches (its ⋮ menu): app settings
    val appPrefs = com.subspace.stickerlab.data.AppPrefs.get(androidx.compose.ui.platform.LocalContext.current)
    val prefs by appPrefs.settings.collectAsState()
    androidx.compose.runtime.SideEffect { NodePics.on = prefs.nodePreviews }
    LaunchedEffect(m, selOne, elNow, prefs.nodeOutRanges) { onOutRanges(selOne.takeIf { prefs.nodeOutRanges }) }
    val grid = prefs.nodeGrid
    val heightFrac = prefs.nodeHeight.coerceIn(0.3f, 0.92f)
    /** The split preview switched on (with a node) or off by hand: the next time the editor opens as it was left. */
    fun split(node: String?) { appPrefs.update { it.copy(nodeSplit = node != null) }; onSideNode(node) }
    LaunchedEffect(elId, m.id) {
        if (prefs.nodeSplit && sideNode == null) (graph.view?.takeIf { graph.node(it) != null } ?: graph.nodes.firstOrNull { it.type == NodeLib.OUTPUT }?.id)?.let(onSideNode)
    }

    fun toScreen(w: Offset) = Offset(w.x * density * zoom + pan.x, w.y * density * zoom + pan.y)
    /** In the half circle at the canvas's right edge, under the add corner, a dropped output is previewed. */
    fun inPreviewZone(s: Offset) = (s - Offset(size.width.toFloat(), PREVIEW_ZONE_Y * density)).getDistance() <= DROP_ZONE_HOT * PREVIEW_ZONE_SCALE * density
    /** In the quarter circle at the canvas's top right, a wire newly drawn is let go into a new node (the add menu). */
    fun inAddZone(s: Offset) = (s - Offset(size.width.toFloat(), 0f)).getDistance() <= DROP_ZONE_HOT * density
    fun toWorld(s: Offset) = Offset((s.x - pan.x) / (density * zoom), (s.y - pan.y) / (density * zoom))
    // the big sockets ([SockDock], the card a wire is held over): where they are, the finger holding the wire (root px)
    val spots = remember { SockSpots() }
    fun fingerOf(w: WireDrag) = canvasRoot + toScreen(w.end)
    // a wire held near the canvas's edge scrolls the view that way, faster the closer (or past) the edge; not in the preview corner
    val wireHeld = wire != null
    LaunchedEffect(wireHeld) {
        if (!wireHeld) return@LaunchedEffect
        val edge = AUTO_SCROLL_EDGE * density
        fun push(p: Float, len: Float) = when {
            p < edge -> (edge - p) / edge
            p > len - edge -> -(p - (len - edge)) / edge
            else -> 0f
        }.coerceIn(-1f, 1f)
        var last = androidx.compose.runtime.withFrameNanos { it }
        // a wire out of the dock starts at the edge: no scrolling until it has been away from it
        var away = wire?.let { !spots.over(fingerOf(it)) } ?: true
        while (true) {
            val now = androidx.compose.runtime.withFrameNanos { it }
            val dt = ((now - last) / 1e9f).coerceAtMost(0.05f); last = now
            val w = wire ?: break
            if (size.width == 0 || size.height == 0) continue
            val s = toScreen(w.end)
            if (spots.over(canvasRoot + s)) continue
            if (inPreviewZone(s) || inAddZone(s)) continue
            // the canvas ends where the dock begins
            val v = Offset(push(s.x, size.width.toFloat()), push(s.y, size.height - spots.panelHeight(SockSpots.DOCK))) * (AUTO_SCROLL_SPEED * density * dt)
            if (v == Offset.Zero) { away = true; continue }
            if (!away) continue
            // the view moves, the finger stays: the wire's end moves on under it
            pan += v
            wire = w.copy(end = w.end - v / (density * zoom))
        }
    }
    fun layoutOf(n: GNode): NodeLayout = NodeLayout.of(
        n, ed::prop, { k -> ed.graph().linkInto(n.id, k) != null },
        if (n.type == com.subspace.stickerlab.anim.ExtraNodes.SWIZZLE) com.subspace.stickerlab.anim.NodeWidths(ed.graph(), ed::prop).swizzle(n.id) else 2,
    )
    /** Where card [id] goes when moved by [d]: with the grid on, snapped so its first socket sits on a grid line. */
    fun snapped(id: String, d: Offset): Offset {
        if (!grid) return d
        val g = ed.graph()
        val n = g.node(id)
        val (x, y, sy) = when {
            n != null -> {
                val lay = layoutOf(n)
                val first = lay.outs.firstOrNull()?.let { lay.outPos(it.key) } ?: lay.ins.firstOrNull()?.let { lay.inPos(it.key) }
                Triple(n.x, n.y, (first?.y ?: (n.y + NodeLayout.HEAD / 2)) - n.y)
            }
            else -> g.group(id)?.let { Triple(it.x, it.y, 0f) } ?: return d
        }
        val nx = Math.round((x + d.x) / GRID) * GRID
        val ny = Math.round((y + d.y + sy) / GRID) * GRID - sy
        return Offset(nx - x, ny - y)
    }
    fun shift(id: String): Offset = moving?.takeIf { id in it.first }?.second?.let { snapped(id, it) } ?: Offset.Zero
    // what is shown: made again only when the graph, its settings or a card's measured size change or cards move
    // (derived: it follows the states the layouts read), not when the view does
    val viewState = remember(ed, graph, m.params, sc, grid, com.subspace.stickerlab.ui.common.SliderLook.compact, NodePics.on) {
        // the cards that stay put while others move keep their layout (the stacks' sizes are measured: always read)
        val kept = java.util.IdentityHashMap<GNode, NodeLayout>()
        val here = graph.nodes.associateBy { it.id }
        androidx.compose.runtime.derivedStateOf {
            ScopeView(graph, sc, { n ->
                if (here[n.id] !== n || n.type == NodeLib.EFFECTS || n.type == com.subspace.stickerlab.anim.MotionNodes.STACK) layoutOf(n)
                else kept.getOrPut(n) { layoutOf(n) }
            }, ::shift)
        }
    }
    val view by viewState
    fun viewNow() = ScopeView(ed.graph(), sc, ::layoutOf, ::shift)
    /** [insetNode], with room made for it (the canvas menu › Make room). */
    fun inset(g: NodeGraph, l: GLink, id: String, at: Offset): NodeGraph {
        val w = g.node(id)?.let { layoutOf(it).w }
        return if (!prefs.nodeInsertMoves || w == null) insetNode(g, l, id, at)
        else insetWithRoom(ScopeView(g, sc, ::layoutOf, ::shift), g, l, id, at, w, if (grid) GRID else 0f)
    }
    /** Node [id] put into wire [l], moved onto it at [w] (its "…" › Inset). */
    fun insetInto(l: GLink, id: String, w: Offset) {
        val at = viewNow().node(id)?.let { Offset(w.x - it.w / 2f, w.y - NodeLayout.HEAD - NodeLayout.ROW / 2f) } ?: w
        ed.setGraph(false) { g -> inset(g, l, id, at) }
    }
    /** [g] ready for [items] to be deleted: the gap they leave closed (the canvas menu › Close gap). */
    fun closed(g: NodeGraph, items: Set<String>): NodeGraph =
        if (prefs.nodeDeleteMoves) closeGap(ScopeView(g, sc, ::layoutOf, ::shift), items, if (grid) GRID else 0f) else g
    /** [items] deleted: a node leaves a joint on its wires (the canvas menu › Keep joint); [bridge]: the junctions among them keep theirs joined. */
    fun deleted(m: Effect, g0: NodeGraph, items: Set<String>, bridge: Boolean = false): Effect {
        val g = closed(g0, items).let { if (bridge) bridgeJunctions(it, items) else it }
        return if (prefs.nodeDeleteJoint) deleteLeavingJoints(m, ScopeView(g, sc, ::layoutOf, ::shift), items) else deleteItems(m, g, items)
    }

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
        selLink = null; selSock = null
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
        // back where it was (a move that turned into a pinch): nothing changed
        if (off.getDistance() < 0.01f) return
        ed.setGraph(false) { g ->
            g.copy(
                nodes = g.nodes.map { if (it.id in ids) snapped(it.id, off).let { o -> it.copy(x = it.x + o.x, y = it.y + o.y) } else it },
                groups = g.groups.map { gr ->
                    var r = if (gr.id in ids) snapped(gr.id, off).let { o -> gr.copy(x = gr.x + o.x, y = gr.y + o.y) } else gr
                    if (gr.id == sc && SCOPE_IN in ids) r = r.copy(inX = r.inX + off.x, inY = r.inY + off.y)
                    if (gr.id == sc && SCOPE_OUT in ids) r = r.copy(outX = r.outX + off.x, outY = r.outY + off.y)
                    r
                },
            )
        }
    }

    /**
     * Tapped output [out] of node [id] (shown at [at]): the Preview node moves next to it (made if
     * there is none), is linked from it and shown; tapped again while shown: the preview is off and
     * the Preview node is removed.
     */
    /** A tap on an output: only takes the preview away when that output is the one previewed. */
    fun tapOutput(id: String, out: String) {
        val g0 = ed.graph()
        val v0 = g0.nodes.firstOrNull { it.type == NodeLib.VIEWER } ?: return
        val cur0 = g0.linkInto(v0.id, "in")
        if (g0.view == v0.id && cur0?.from == id && cur0.out == out) {
            ed.setGraph(false) { it.without(v0.id).copy(view = null) }
            if (lastView == v0.id) lastView = null
        }
    }

    /** Previews output [out] of [id] through the Preview node, made or moved next to it. */
    fun viewOutput(id: String, out: String, at: Offset) {
        val g0 = ed.graph()
        val v0 = g0.nodes.firstOrNull { it.type == NodeLib.VIEWER }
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
            // into an input: the new node left of where the wire was let go (its output there)
            val x = if (req.into != null) req.at.x - NodeLayout.of(GNode(id, def.id, 0f, 0f), ed::prop).w else req.at.x
            val y = if (def.id == NodeLib.REROUTE) req.at.y - NodeLayout.of(GNode(id, def.id, 0f, 0f), ed::prop).h / 2f // a joint: level with the wire
                else if (req.into != null) req.at.y - NodeLayout.HEAD - NodeLayout.ROW / 2 else req.at.y
            var ng = g.copy(nodes = g.nodes + GNode(
                id, def.id, x, y, group = sc, ref = when (def.id) {
                    NodeGraph.JUMP_IN -> nextJump(g)
                    com.subspace.stickerlab.data.Grabs.STORE -> com.subspace.stickerlab.data.Grabs.newName(doc, g)
                    NodeLib.BUFFER_WRITE -> (1..99).map { "Buffer $it" }.first { nm -> com.subspace.stickerlab.anim.Buffers.names(doc).none { it.first == nm } && g.nodes.none { it.ref == nm } }
                    NodeLib.BUFFER_READ -> (g.nodes.filter { it.type == NodeLib.BUFFER_WRITE }.map { it.ref } + com.subspace.stickerlab.anim.Buffers.names(doc).map { it.first }).distinct().singleOrNull() ?: ""
                    // the scene's only grab write is the one meant
                    com.subspace.stickerlab.data.Grabs.READ -> com.subspace.stickerlab.data.Grabs.sources(doc).map { it.node.ref }.distinct().singleOrNull() ?: ""
                    else -> ""
                },
                // a vector stack's first operation: its vectors as one number (in the bar, no x / y row)
                ints = if (def.id == com.subspace.stickerlab.anim.MathStack.VTYPE) mapOf(NodeGraph.SINGLE + "b" to true, NodeGraph.SINGLE + "c" to true) else emptyMap(),
                // a new Shader node starts with a small working shader to edit
                shader = when (def.id) {
                    com.subspace.stickerlab.anim.ShaderNode.TYPE -> com.subspace.stickerlab.anim.ShaderNode.STARTER.copy(id = com.subspace.stickerlab.data.Ids.new("sh"))
                    com.subspace.stickerlab.anim.CodeFn.TYPE -> com.subspace.stickerlab.anim.CodeFn.STARTER.copy(id = com.subspace.stickerlab.data.Ids.new("sh"))
                    else -> null
                },
            ))
            req.from?.let { (from, out) ->
                val t = NodeCompiler.outType(g, from, out)
                val ins = def.ins.filter { !it.hidden }
                val target = ins.firstOrNull { it.type == t } ?: (if (t == ST.IMAGE) null else ins.firstOrNull { it.type != ST.IMAGE && converts(t, it.type) }) ?: ins.firstOrNull { converts(t, it.type) } ?: ins.firstOrNull()
                if (target != null) ng = spaceNewLinks(ScopeView(ng, sc, ::layoutOf, ::shift), g, ng.withLink(GLink(from, out, id, target.key)))
            }
            req.into?.let { (to, input) ->
                val t = g.node(to)?.let { NodeLib.of(it)?.input(input)?.type } ?: ST.ANY
                val out = def.outs.firstOrNull { it.type == t } ?: (if (t == ST.IMAGE) null else def.outs.firstOrNull { it.type != ST.IMAGE && converts(it.type, t) }) ?: def.outs.firstOrNull { converts(it.type, t) } ?: def.outs.firstOrNull()
                if (out != null) ng = spaceNewLinks(ScopeView(ng, sc, ::layoutOf, ::shift), g, ng.withLink(GLink(id, out.key, to, input)))
            }
            // into the selected wire: between its two ends (as Inset does), if the node takes one in and gives one out
            req.wire?.let { l ->
                val nn = ng.node(id)
                if (nn != null && g.links.any { it.same(l) } && nn.type != NodeLib.OUTPUT && nn.type != NodeGraph.JUMP_IN && nn.type != NodeGraph.JUMP_OUT) {
                    val lay = NodeLayout.of(nn, ed::prop)
                    ng = inset(ng, l, id, Offset(req.at.x - lay.w / 2f, req.at.y - lay.h / 2f))
                    selLink = null
                }
            }
            selection = setOf(id)
            ng
        }
    }

    /** Where socket ([item], [key]) is in the scope shown. */
    fun socketAt(v: ScopeView, item: String, key: String, input: Boolean): Offset? = when (item) {
        SCOPE_IN -> v.inCard?.pos(key)
        SCOPE_OUT -> v.outCard?.pos(key)
        else -> {
            // the extra sockets ([GNode.ports]): keys marked with [ALT]
            val alt = key.startsWith(ALT); val k = key.removePrefix(ALT)
            v.node(item)?.let { if (input) (if (alt) it.topInPos(k) else it.inPos(k)) else (if (alt) it.bottomOutPos(k) else it.outPos(k)) }
                ?: v.group(item)?.let { if (input) it.inPos(k) else it.outPos(k) }
        }
    }

    /** The middle of wire [l] in the scope shown (null: an end is not in it). */
    fun wireMid(l: GLink): Offset? {
        val v = viewNow()
        val a = socketAt(v, l.from, l.out, false) ?: return null
        val b = socketAt(v, l.to, l.input, true) ?: return null
        return Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
    }
    /** The picked wire with a joint in its middle / made wireless (a pair of jumps), as with the connection mode's tools. */
    fun jointIn() { selLink?.let { l -> wireMid(l)?.let { at -> ed.setGraph(false) { g -> junction(g, listOf(l to at), sc) } } }; selLink = null }
    fun jumpIn() { selLink?.let { l -> wireMid(l)?.let { at -> ed.setGraph(false) { jumper(viewNow(), listOf(l to at)) } } }; selLink = null }

    /** A wire starts at socket [key] of card [item] (an input: its link picked up, or a wire back to an output). */
    fun startWire(item: String, key0: String, input: Boolean) {
        val g = ed.graph()
        val v = viewNow()
        val at = socketAt(v, item, key0, input) ?: return
        val alt = key0.startsWith(ALT)
        val key = key0.removePrefix(ALT)
        // an input taken on its other socket: this one is greyed out
        if (input && v.node(item) != null && v.inputTakenElsewhere(item, key, alt)) return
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
                            WireDrag(Src.Real(fed.from, fed.out), null, v.ends(fed)?.first ?: at, at, typeOut(fed.from, fed.out), fresh = false)
                        } else WireDrag(null, Dst.Group(item, key), at, at, p.sock.type)
                    }
                    !input -> WireDrag(Src.Real(item, key, alt), null, at, at, typeOut(item, key))
                    else -> {
                        val l = g.linkInto(item, key)
                        if (l != null) {
                            // pick the wire up (Blender): from its output, this input let go
                            ed.setGraph(true) { gg -> gg.copy(links = gg.links.filterNot { it.same(l) }) }
                            WireDrag(Src.Real(l.from, l.out, l.outBottom && v.node(l.from)?.altOut != null), null, v.ends(l)?.first ?: at, at, typeOut(l.from, l.out), fresh = false)
                        } else WireDrag(null, Dst.Real(item, key, alt), at, at, g.node(item)?.let { NodeLib.of(it)?.input(key)?.type } ?: ST.ANY)
                    }
                }
            }
        }
    }

    /** The card wire [w] comes from (its fields do not take it). */
    fun ownCard(w: WireDrag): String? = when {
        w.src is Src.Real -> ed.graph().shownAs(w.src.node, sc)
        w.src != null -> SCOPE_IN
        w.dst is Dst.Real -> w.dst.node
        w.dst is Dst.Group -> w.dst.group
        else -> SCOPE_OUT
    }
    fun fieldFits(w: WireDrag, f: SockField) = takesWire(f, w.src != null, w.type, ownCard(w))

    /** Wire [w] let go on the big socket [f]: linked as if it were let go on the socket itself. */
    fun dropOn(w: WireDrag, f: SockField) {
        val v = viewNow()
        val src = w.src ?: f.src ?: return
        val dst = w.dst ?: f.dst ?: return
        ed.setGraph(true) { g0 -> spaceNewLinks(v, g0, connect(g0, sc, src, dst)) }
    }

    /** The input / output socket near the end of wire [w] (as where it goes, let go there). */
    fun hitIn(v: ScopeView, w: WireDrag) = v.inputs().minByOrNull { (it.first - w.end).getDistance() }?.takeIf { (it.first - w.end).getDistance() <= 26f / zoom }
    fun hitOut(v: ScopeView, w: WireDrag) = v.outputs().minByOrNull { (it.first - w.end).getDistance() }?.takeIf { (it.first - w.end).getDistance() <= 26f / zoom }

    /** What wire [w] would be linked to, let go now ([drop]); null: nothing (also when the link would close a loop). */
    fun targetOf(v: ScopeView, w: WireDrag): WireTarget? {
        val finger = fingerOf(w)
        val t = if (spots.over(finger)) {
            val f = spots.at(finger)?.takeIf { fieldFits(w, it) } ?: return null
            WireTarget(w.src ?: f.src ?: return null, w.dst ?: f.dst ?: return null, socketAt(v, f.item, f.key, f.input))
        } else if (w.src != null) {
            if (w.src is Src.Real && inPreviewZone(toScreen(w.end))) return null
            hitIn(v, w)?.let { WireTarget(w.src, it.second, it.first) }
        } else if (w.dst != null) hitOut(v, w)?.let { WireTarget(it.second, w.dst, it.first) }
        else null
        return t?.takeIf { connect(v.g, sc, it.src, it.dst) != v.g }
    }

    /** The end of wire [w] that is named at the top left: the field it would go to ([t]), else where it comes from: name, card, type. */
    fun wireName(v: ScopeView, w: WireDrag, t: WireTarget?): Triple<String, String, ST> {
        val input = (w.src != null) == (t != null)
        fun card(id: String) = v.g.node(id)?.let { n -> n.title(NodeLib.of(n)?.label ?: "") } ?: v.g.group(id)?.name ?: ""
        fun port(p: PortSock?, card: String) = Triple(p?.label?.ifBlank { p.sock.key } ?: "New port", card, p?.sock?.type ?: w.type)
        return if (input) when (val d = t?.dst ?: w.dst) {
            is Dst.Real -> {
                val s = v.node(d.node)?.ins?.firstOrNull { it.key == d.input } ?: v.g.node(d.node)?.let { NodeLib.of(it)?.input(d.input) }
                Triple(s?.label?.ifBlank { null } ?: d.input, card(d.node), s?.type ?: w.type)
            }
            is Dst.Group -> port(v.group(d.group)?.ins?.firstOrNull { it.port.key == d.port }, card(d.group))
            is Dst.ScopeOut -> port(v.outCard?.ports?.firstOrNull { it.port.key == d.port }, "Group output")
            else -> port(null, "Group output")
        } else when (val o = t?.src ?: w.src) {
            is Src.Real -> {
                val s = v.node(o.node)?.outs?.firstOrNull { it.key == o.out } ?: v.g.node(o.node)?.let { NodeLib.of(it)?.output(o.out) }
                Triple(s?.label?.ifBlank { null } ?: "Out", card(o.node), NodeCompiler.outType(v.g, o.node, o.out))
            }
            is Src.ScopeIn -> port(v.inCard?.ports?.firstOrNull { it.port.key == o.port }, "Group input")
            else -> port(null, "Group input")
        }
    }

    /** Ends a wire: linked to the socket under its end, the add menu (let go in the top left corner: a new node beside its socket), else nothing. */
    fun drop(w: WireDrag) {
        // on a panel of big sockets: only its fields take the wire, not what is behind it
        val finger = fingerOf(w)
        if (spots.over(finger)) {
            spots.at(finger)?.takeIf { fieldFits(w, it) }?.let { dropOn(w, it) }
            commit(); return
        }
        val v = viewNow()
        // an output's wire let go in the preview corner (top right): previewed
        if (w.src is Src.Real && inPreviewZone(toScreen(w.end))) {
            viewOutput(w.src.node, w.src.out, w.anchor)
            commit(); return
        }
        if (w.src != null) {
            val hit = hitIn(v, w)
            if (hit != null) ed.setGraph(true) { g0 -> spaceNewLinks(v, g0, connect(g0, sc, w.src, hit.second)) }
            // a wire newly drawn out of an output let go in the add corner: the add menu, the new node right of the output; elsewhere just let go
            else if (w.src is Src.Real && w.fresh && inAddZone(toScreen(w.end))) addReq = AddReq(w.anchor + Offset(70f, 0f), w.src.node to w.src.out)
        } else if (w.dst != null) {
            val hit = hitOut(v, w)
            if (hit != null) ed.setGraph(true) { g0 -> spaceNewLinks(v, g0, connect(g0, sc, hit.second, w.dst)) }
            // an input's wire let go in the add corner: the add menu, the new node left of the input, its output linked into it
            else if (w.dst is Dst.Real && w.fresh && inAddZone(toScreen(w.end))) addReq = AddReq(w.anchor - Offset(40f, 0f), into = w.dst.node to w.dst.input)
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
        selSock?.let { sk ->
            val n = graph.node(sk.node) ?: return@let
            val d = NodeLib.of(n)
            val label = if (sk.input) d?.input(sk.key)?.label else d?.output(sk.key)?.label
            NodeClipboard.add(NodeClipboard.Socket("${d?.label ?: n.id} › ${label?.ifBlank { null } ?: sk.key} (${if (sk.input) "In" else "Out"})", m.id, sk.node, sk.key, sk.input))
            return
        }
        if (mode == EdMode.CONNECT) {
            val l = selLink ?: return
            val d = graph.node(l.from)?.let { NodeLib.of(it) }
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
            is NodeClipboard.Socket -> if (e.mod == m.id) ed.setGraph(false) { g -> pasteSocket(g, e, selSock, viewNow().realNodes(selection), ed::prop) }
            null -> {}
        }
    }

    /** Deletes [items]; when junctions with wires through them are among them, asks first whether their wires stay joined. */
    fun deleteAsking(items: Set<String>) {
        if (junctionsWired(ed.graph(), items).isNotEmpty()) { deleteAsk = items; return }
        ed.change(false) { mm, g -> deleted(mm, g, items) }
        selection = emptySet()
    }

    fun deleteSelection() {
        if (mode == EdMode.CONNECT || selLink != null) {
            val l = selLink ?: return
            ed.setGraph(false) { g -> cutLinks(g, listOf(l)) }
            selLink = null
            return
        }
        val items = selection - SCOPE_IN - SCOPE_OUT
        if (items.isEmpty()) return
        deleteAsking(items)
    }

    /** Node [n] can go into a wire: it has an input and an output (not the Output, not a Jump). */
    fun canInset(n: GNode): Boolean {
        val d = NodeLib.of(n) ?: return false
        return n.type != NodeLib.OUTPUT && n.type != NodeGraph.JUMP_IN && n.type != NodeGraph.JUMP_OUT && d.outs.isNotEmpty() && d.ins.any { !it.hidden }
    }

    fun actionsFor(id: String): List<NodeAction> {
        val g = ed.graph()
        val items = if (id in selection) selection - SCOPE_IN - SCOPE_OUT else setOf(id)
        val gr = g.group(id)
        if (gr != null) return listOf(
            NodeAction("Open group", Icons.Filled.OpenInFull, compact = true) { open(id) },
            NodeAction("Rename", Icons.Filled.Edit, inTitle = true) { renameFor = id },
            NodeAction("Pack", Icons.Filled.Inventory2, GROUP_COLOR, group = 10, compact = true) { pack(items) },
            NodeAction("Unpack", Icons.Filled.Unarchive, BLUE, group = 10, compact = true) { ed.setGraph(false) { it.unpack(id) }; selection = emptySet() },
            NodeAction(
                "Node", Icons.Filled.Inventory2, BLUE, heading = "Copy · Paste",
                paste = { paste(NodeClipboard.entries.firstOrNull { it is NodeClipboard.Nodes }) }, canPaste = NodeClipboard.entries.any { it is NodeClipboard.Nodes },
            ) { copyItems(viewNow(), cur, items)?.let { NodeClipboard.add(it) } },
            NodeAction("Delete", Icons.Filled.Delete, RED, group = 11, compact = true) { ed.change(false) { mm, gg -> deleted(mm, gg, items) }; selection = emptySet() },
        )
        val n = g.node(id) ?: return emptyList()
        val d = NodeLib.of(n)
        val firstOut = d?.outs?.firstOrNull()
        val vals = NodeClipboard.entries.firstOrNull { it is NodeClipboard.Values && it.type == n.type } as? NodeClipboard.Values
        val viewing = g.view.let { gv -> gv != null && g.linkInto(gv, "in")?.let { it.from == id } == true }
        // by kind (a line between them in the menu): view, copy, edit, delete
        return buildList {
            // the header's switch: on = the node works (off: muted)
            if (n.type != NodeLib.OUTPUT) add(NodeAction("Enabled", Icons.Filled.Block, on = !n.muted, toggle = true) {
                ed.setGraph(false) { gg -> gg.copy(nodes = gg.nodes.map { if (it.id in items && it.type != NodeLib.OUTPUT) it.copy(muted = !n.muted) else it }) }
            })
            // one row of icons by kind: looking at it (previews, its values on the group's card) | into a group, into a wire | delete
            if (firstOut != null) add(NodeAction("Preview", Icons.Filled.Visibility, Color(0xFFB69DF8), on = viewing, compact = true) {
                viewNow().node(id)?.outPos(firstOut.key)?.let { viewOutput(id, firstOut.key, it) }
            })
            // beside the Preview: the node's result on the right of the upper screen, the scene left of it
            if (firstOut != null || n.type == NodeLib.OUTPUT) add(NodeAction("Side preview", Icons.Filled.VerticalSplit, Color(0xFFB69DF8), on = sideNode == id, compact = true) {
                split(if (sideNode == id) null else id)
            })
            if (exposable(g, n, ed::prop).isNotEmpty() || n.type in com.subspace.stickerlab.anim.SourceNodes.TYPES) add(NodeAction("Inputs", Icons.AutoMirrored.Filled.Input, on = g.exposed.any { it.startsWith("$id.") }, compact = true) { exposeFor = id })
            if (n.type != NodeLib.OUTPUT) add(NodeAction(if (items.size > 1) "Pack ${items.size}" else "Pack", Icons.Filled.Inventory2, GROUP_COLOR, group = 10, compact = true) { pack(items) })
            if (canInset(n)) add(NodeAction("Inset into a wire", Icons.Filled.Login, YELLOW, on = insetFor == id, group = 10, compact = true) { insetFor = id; selection = setOf(id) })
            if (n.type != NodeLib.OUTPUT) add(NodeAction("Delete", Icons.Filled.Delete, RED, group = 11, compact = true) { deleteAsking(items) })
            // the card's own name (shown instead of its kind's), beside the title
            if (n.type != NodeLib.OUTPUT) add(NodeAction("Rename", Icons.Filled.Edit, on = n.name.isNotBlank(), inTitle = true) { nameNodeFor = id })
            // number inputs: whole numbers or fractions, one switch each
            val numSocks = d?.visibleInputs { k -> ed.prop(id, k) }.orEmpty().filter { (it.type == ST.FLOAT || (it.type == ST.VECTOR && it.implicit == Implicit.NONE)) && !it.hidden }
            if (numSocks.isNotEmpty()) add(NodeAction("Numbers and vectors", Icons.Filled.Numbers, custom = { IntTogglesPanel(ed, id, numSocks) }) {})
            // what the card's edges hold
            if (n.type != NodeLib.REROUTE && n.type != NodeGraph.JUMP_IN && n.type != NodeGraph.JUMP_OUT) add(NodeAction("Sockets", Icons.Filled.SwapVert, custom = {
                val cur = ed.graph().node(id)?.let { NodeSides.of(it) } ?: NodeSides.of(n)
                SidePicker(cur) { i, v ->
                    val next = NodeSides.set(cur, i, v)
                    ed.setGraph(false) { gg -> gg.copy(nodes = gg.nodes.map { if (it.id in items) it.copy(sides = next, ports = false) else it }) }
                }
            }) {})
            // copy / paste rows: copy on the left, paste on the right (the latest that fits)
            val nodesClip = NodeClipboard.entries.firstOrNull { it is NodeClipboard.Nodes }
            val sockClip = NodeClipboard.entries.firstOrNull { it is NodeClipboard.Socket && it.mod == cur.id && it.node != id } as? NodeClipboard.Socket
            add(NodeAction(
                "Node", Icons.Filled.Inventory2, BLUE, enabled = n.type != NodeLib.OUTPUT, group = 1, heading = "Copy · Paste",
                paste = { paste(nodesClip) }, canPaste = nodesClip != null,
            ) { copyItems(viewNow(), cur, items)?.let { NodeClipboard.add(it) } })
            add(NodeAction(
                "Values", Icons.Filled.Tune, BLUE, group = 1,
                paste = { vals?.let { v -> ed.change(false) { mm, gg -> pasteValues(mm.copy(graph = gg), gg, v, items) } } }, canPaste = vals != null,
            ) { NodeClipboard.add(copyValues(cur, n)) })
            // a link: copies its first output; pastes the copied socket onto it (an output into its input, its output into a copied input)
            add(NodeAction(
                "Link", Icons.Filled.Link, GREEN, enabled = firstOut != null, group = 1,
                paste = { sockClip?.let { e -> ed.setGraph(false) { gg -> pasteSocket(gg, e, null, items, ed::prop) } } }, canPaste = sockClip != null,
            ) {
                if (firstOut != null) NodeClipboard.add(NodeClipboard.Socket("${d.label} › ${firstOut.label.ifBlank { "out" }} (Out)", cur.id, id, firstOut.key))
            })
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

    CompositionLocalProvider(LocalActionPanel provides actionPanel, LocalNodePopup provides nodePopup) {
    Surface(
        modifier.fillMaxWidth().then(if (dockHeight != null) Modifier.height(dockHeight) else Modifier.fillMaxHeight(if (landscape) 1f else heightFrac))
            .onGloballyPositioned { onTop(it.boundsInRoot().top) },
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        tonalElevation = 4.dp, shadowElevation = 12.dp,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column {
            // ---- NodeEditorHeader: Node Editor Top Bar, by mode ----
            val tint = when (mode) { EdMode.SELECT -> MaterialTheme.colorScheme.primary; EdMode.CONNECT -> YELLOW; EdMode.NORMAL -> null }
            Row(
                Modifier.fillMaxWidth().height(44.dp)
                    .then(if (tint != null) Modifier.background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.22f), MaterialTheme.colorScheme.surfaceContainer))) else Modifier)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // the grip: drag up / down for the panel's height (landscape: left / right for its width)
                val screenH = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * density
                Row(
                    Modifier.fillMaxHeight().then(if (landscape) Modifier.sidePanelResize(com.subspace.stickerlab.data.AppPrefs.get(androidx.compose.ui.platform.LocalContext.current)) else if (dockHeight != null) dockResize else Modifier.pointerInput(Unit) {
                        detectVerticalDragGestures { ch, dy -> ch.consume(); appPrefs.update { it.copy(nodeHeight = (it.nodeHeight - dy / screenH).coerceIn(0.3f, 0.92f)) } }
                    }).padding(start = 2.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GripDots(MaterialTheme.colorScheme.onSurfaceVariant)
                }
                when (mode) {
                    EdMode.NORMAL -> {}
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
                    // as on the Effects tab: what belongs together over one bracket (here: what is shown)
                    Row(Modifier.padding(end = 4.dp).bracket(Color(0xFFB69DF8)), verticalAlignment = Alignment.CenterVertically) {
                    // the preview on / off: off = the Output and the scene; on again = what was previewed last
                    // (else the Preview node, else the selected node)
                    val viewOn = graph.view != null
                    graph.view?.let { lastView = it }
                    val canView = viewOn || listOfNotNull(lastView, graph.nodes.firstOrNull { it.type == NodeLib.VIEWER }?.id, selection.singleOrNull()).any { graph.node(it) != null }
                    // (only with a Preview node; and while something is previewed, to get back)
                    if (viewOn || graph.nodes.any { it.type == NodeLib.VIEWER }) ToolButton(
                        if (viewOn) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        if (viewOn) "Preview on (tap: back to the Output and the scene)" else "Preview off (tap: preview again)",
                        if (viewOn) Color(0xFFB69DF8) else null, enabled = canView,
                    ) {
                        if (viewOn) ed.setGraph(false) { it.copy(view = null) }
                        else {
                            val g = ed.graph()
                            val to = listOfNotNull(lastView, g.nodes.firstOrNull { it.type == NodeLib.VIEWER }?.id, selection.singleOrNull())
                                .firstOrNull { g.node(it) != null && g.node(it)?.type != NodeLib.OUTPUT }
                            if (to != null) ed.setGraph(false) { it.copy(view = to) }
                        }
                    }
                    // the split preview: the scene and a node's result side by side (the selected node, else the previewed one, else the Output)
                    ToolButton(
                        Icons.Filled.VerticalSplit,
                        if (sideNode != null) "Split preview on (tap: off)" else "Split preview: the scene and the selected node's result side by side",
                        if (sideNode != null) Color(0xFFB69DF8) else null,
                    ) {
                        if (sideNode != null) split(null)
                        else listOfNotNull(selOne, graph.view, graph.nodes.firstOrNull { it.type == NodeLib.OUTPUT }?.id).firstOrNull { graph.node(it) != null }?.let { split(it) }
                    }
                    }
                    // a wire selected: an orange dot, and the new node goes into it
                    val into = selLink?.takeIf { l -> graph.links.any { it.same(l) } }
                    Box(Modifier.padding(end = 4.dp).bracket(GREEN)) {
                        ToolButton(Icons.Filled.Add, if (into != null) "Add a node into the selected wire" else "Add a node", GREEN) {
                            val center = toWorld(Offset(size.width / 2f, size.height / 3f))
                            addReq = if (into != null) AddReq(wireMid(into) ?: center, wire = into) else AddReq(center)
                        }
                        if (into != null) Box(Modifier.align(Alignment.TopEnd).padding(top = 7.dp, end = 5.dp).size(8.dp).clip(CircleShape).background(Color(0xFFFB923C)).border(1.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape))
                    }
                    // a wire selected: its shape, in a dropdown
                    into?.let { l -> WireShapeButton(graph, l, onJoint = ::jointIn, onJump = ::jumpIn, onAll = { st -> ed.setGraph(false) { g -> g.copy(lineStyle = st, links = g.links.map { it.copy(style = -1) }) } }) { st -> ed.setGraph(false) { g -> g.copy(links = g.links.map { if (it.same(l)) it.copy(style = st) else it }) } } }
                    Row(Modifier.bracket(BLUE)) {
                    ToolButton(Icons.Filled.ContentCopy, when { selSock != null -> "Copy the socket"; mode == EdMode.CONNECT -> "Copy the wire's output"; else -> "Copy" }, BLUE, enabled = selSock != null || if (mode == EdMode.CONNECT) selLink != null else selection.isNotEmpty()) { copySelection() }
                    PasteButton(enabled = NodeClipboard.entries.isNotEmpty()) { paste() }
                    }
                    if (mode == EdMode.SELECT) ToolButton(Icons.Filled.Inventory2, "Pack into a group", GROUP_COLOR, enabled = selection.any { it != SCOPE_IN && it != SCOPE_OUT }) { pack(selection) }
                    ToolButton(Icons.Filled.Delete, if (mode == EdMode.CONNECT || selLink != null) "Delete the wire" else "Delete", RED, enabled = if (mode == EdMode.CONNECT || selLink != null) selLink != null else selection.any { graph.node(it)?.type != NodeLib.OUTPUT }) { deleteSelection() }
                    // the canvas's switches: the grid, the nodes' pictures
                    Box {
                        var menu by remember { mutableStateOf(false) }
                        ToolButton(Icons.Filled.MoreVert, "View options", if (grid || menu) MaterialTheme.colorScheme.primary else null) { menu = true }
                        CanvasMenu(menu, prefs, { change -> appPrefs.update(change) }) { menu = false }
                    }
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
            val errorText = errors.entries.firstOrNull()?.let { (id, msg) -> (graph.node(id)?.let { NodeLib.of(it)?.label } ?: "Graph") + ": " + msg }
            // (the tools say what they are in the bar: no line of text for them, only for the inset under way)
            val hint = if (insetFor != null) "Inset: tap a wire or its circle to put ${graph.node(insetFor!!)?.let { NodeLib.of(it)?.label } ?: "the node"} into it (tap empty space: cancel)" else null
            when {
                errorText != null -> Text(errorText, fontSize = 11.sp, color = MaterialTheme.colorScheme.error, maxLines = 2, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
                hint != null -> Text(hint, fontSize = 11.sp, color = YELLOW, maxLines = 2, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
            }
            // ---- canvas ----
            val bg = MaterialTheme.colorScheme.surfaceContainerLowest
            // (half as far from the background as the outlines: the grid stays behind the nodes)
            val dot = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            val accent = MaterialTheme.colorScheme.primary
            val plain = MaterialTheme.colorScheme.outline
            /** Between the lines of a vector's wire: the canvas. */
            val between = bg
            val edNow by rememberUpdatedState(ed)
            val drawing = mode == EdMode.SELECT || (mode == EdMode.CONNECT && connTool != ConnTool.ADJUST)
            Box(
                Modifier.weight(1f).fillMaxWidth().clipToBounds().background(bg)
                    .onSizeChanged { size = it }
                    .onGloballyPositioned { canvasRoot = it.positionInRoot() }
                    // counts the fingers before the cards see a move (a second one: the cards let the canvas pan / zoom)
                    .pointerInput(Unit) {
                        val fingers = CanvasFingers
                        awaitEachGesture {
                            // a new gesture: no control has it yet (they claim it in this same pass, after the canvas)
                            fingers.claimed = false; fingers.most = 0
                            // the effect as it was when the first finger came down
                            var before: Effect? = null
                            while (true) {
                                val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                fingers.count = ev.changes.count { it.pressed }
                                val one = fingers.most <= 1
                                fingers.most = maxOf(fingers.most, fingers.count)
                                if (before == null) before = edNow.mod()
                                if (fingers.most > 1) {
                                    // a pan / zoom after all: whatever the first finger was dragging (a slider, a wire, a color) is as it was,
                                    if (one && fingers.claimed) { val was = before; edNow.change(true) { _, _ -> was } }
                                    if (one) { wire = null; laneDrag = null }
                                    // and no control takes any more of this gesture (the canvas's own pan / zoom goes by the places)
                                    ev.changes.forEach { it.consume() }
                                }
                                if (fingers.count == 0) break
                            }
                        }
                    }
                    .pointerInput(drawing) {
                        // one finger: pans (or, with a drawing tool, draws its stroke); two: pan and zoom
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val t0 = down.uptimeMillis
                            val pts = arrayListOf(down.position)
                            var last = down.position
                            var multi = false
                            var stop = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                val pressed = ev.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                // two fingers: always the canvas's (a card's header lets go of them)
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
                                    // a card holds the finger (its header, a socket or a control): no pan, no stroke
                                    if (ch.isConsumed || CanvasFingers.claimed) { stop = true; continue }
                                    if (ch.positionChanged()) {
                                        if (drawing) { pts += ch.position; stroke = pts.map(::toWorld); last = ch.position }
                                        // one finger pans only once it has been down a moment (a second one may still come: a pinch); then it catches up
                                        // (the canvas menu › 2 fingers: never)
                                        else if (!prefs.twoFingerPan && ch.uptimeMillis - t0 >= CANVAS_PAN_DELAY) { pan += ch.position - last; last = ch.position }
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
                                val ins = insetFor
                                if (ins != null) {
                                    // inset: the wire tapped runs through the node (moved onto it)
                                    val w = toWorld(p)
                                    val g = ed.graph()
                                    val vv = viewNow()
                                    val hit = vv.shown().map { (l, e) -> l to distanceTo(vv.polyline(l, e), w) }
                                        .filter { it.second <= 16f / zoom && it.first.from != ins && it.first.to != ins }.minByOrNull { it.second }?.first
                                    if (hit != null) insetInto(hit, ins, w)
                                    insetFor = null
                                } else if (mode == EdMode.CONNECT) {
                                    val w = toWorld(p)
                                    val g = ed.graph()
                                    val vv = viewNow()
                                    selLink = vv.shown().map { (l, e) -> l to distanceTo(vv.polyline(l, e), w) }
                                        .filter { it.second <= 12f / zoom }.minByOrNull { it.second }?.first
                                } else { selection = emptySet(); selLink = null; selSock = null }
                            },
                            onDoubleTap = { if (mode == EdMode.NORMAL) addReq = AddReq(toWorld(it)) },
                        )
                    },
            ) {
                val style = graph.lineStyle
                val selReal = remember(selection, graph, sc) { view.realNodes(selection) }
                // (the view moves without composing or routing again: only drawing and placing read pan and zoom)
                val wires by remember(viewState) { androidx.compose.runtime.derivedStateOf { Wires(viewState.value, laneDrag, ed::prop) } }
                val routes = wires.routes
                Canvas(Modifier.fillMaxSize()) {
                    // the dot grid, moving with the canvas
                    val step = 24f * density * zoom
                    if (step > 6f) {
                        val dots = ArrayList<Offset>()
                        var x = pan.x % step; while (x < this.size.width) {
                            var y = pan.y % step; while (y < this.size.height) { dots += Offset(x, y); y += step }
                            x += step
                        }
                        // all in one go: hundreds of them, every frame the view moves
                        drawPoints(dots, androidx.compose.ui.graphics.PointMode.Points, dot, strokeWidth = (if (grid) 3.2f else 2.4f) * density, cap = StrokeCap.Round)
                    }
                    // what of the canvas is on screen, with room for a wire's glow and hops
                    val sight = Rect(toWorld(Offset.Zero), toWorld(Offset(this.size.width, this.size.height))).inflate(12f)
                    for (r in routes) {
                        val (l, _, c, fromType, toType, look) = r
                        if (!wireBox(c, look).overlaps(sight)) continue
                        val from = if (graph.plainWires) plain else typeColor(fromType)
                        val to = if (graph.plainWires) plain else typeColor(toType)
                        val bad = l in loops || l.to in errors
                        val glow = when {
                            selLink?.same(l) == true -> YELLOW
                            mode == EdMode.CONNECT -> null
                            l.from in selReal || l.to in selReal -> accent
                            else -> null
                        }
                        drawWire(c, look, if (bad) Color(0xFFE5484D) else from, if (bad) Color(0xFFE5484D) else to, density * zoom, ::toScreen, wires.uprights, glow,
                            dashed = graph.node(l.to)?.type == NodeLib.VIEWER, strands = r.strands, gap = between, alpha = r.alpha && !graph.plainWires)
                    }
                    // the preview circle's stub: dotted, from the output to the circle
                    previewMark(graph, view)?.let { (_, at) ->
                        val dir = graph.linkInto(graph.nodes.first { it.type == NodeLib.VIEWER && it.group == sc }.id, "in")?.outBottom == true
                        val from = if (dir) at - Offset(0f, 20f) else at - Offset(20f, 0f)
                        drawLine(
                            Color(0xFFB69DF8), toScreen(from), toScreen(at), 2f * density * zoom,
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4f * density * zoom, 3f * density * zoom)),
                        )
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
                if (!sideActive) NodeThumbsLayer(view.nodes, thumbs, selOne, { zoom }, ::toScreen, (doc.output.actualCs * 10L).coerceAtLeast(200L))
                val sockPick = SockPick(selSock) { r -> selSock = if (r.input && selSock == r) null else r; selLink = null }
                // a Math / Vector operation dragged onto another such card: moved there, at the place under the finger
                val stepDrop: (String, String, Offset) -> Boolean = { from, step, root ->
                    val w = toWorld(root - canvasRoot)
                    val v = viewNow()
                    val target = v.nodes.firstOrNull { l ->
                        l.n.id != from && l.n.type in com.subspace.stickerlab.anim.MathStack.TYPES && v.boxes()[l.n.id]?.contains(w) == true
                    }
                    if (target == null) false else {
                        val box = v.boxes()[target.n.id]!!
                        val y = w.y - box.top
                        val at = target.mrows.filter { it.key == null }.count { it.top + it.h / 2f < y }
                        val r = MathStackEdit.moveAcross(ed.mod(), ed.graph(), from, step, target.n.id, at)
                        if (r == null) false else { ed.change(false) { _, _ -> r }; selection = setOf(target.n.id); true }
                    }
                }
                // the field a held wire would go to: marked, and named at the top left
                val target = wire?.let { targetOf(view, it) }
                val overKey = (target?.dst as? Dst.Real)?.takeIf { wire?.src != null }
                CompositionLocalProvider(LocalSockPick provides sockPick, LocalNodeSource provides { id -> sourceFor = id }, LocalStepDrop provides stepDrop, LocalWireLook provides graph.lineStyle, LocalNodeStills provides thumbs.stills) {
                for (lay in view.nodes) key(lay.n.id) {
                    val n = lay.n
                    CompositionLocalProvider(LocalWireOver provides overKey?.takeIf { it.node == n.id }?.input) { NodeCard(
                        lay, ed, m, { toScreen(Offset(n.x, n.y)) }, { zoom }, n.id in selection && mode != EdMode.SELECT, errors[n.id],
                        linked = graph.links.filter { it.to == n.id }.map { it.input }.toSet(),
                        onSelect = { tapItem(n.id) },
                        onMove = { d -> moveItem(n.id, d) },
                        onMoveEnd = { moveEnd() },
                        onWireStart = { k, input -> startWire(n.id, k, input) },
                        onWireMove = { d -> wire = wire?.let { it.copy(end = it.end + d) } },
                        onWireEnd = { wire?.let { drop(it) }; wire = null },
                        onRamp = { rampFor = n.id },
                        onOutTap = { k -> tapOutput(n.id, k) },
                        picked = mode == EdMode.SELECT && n.id in selection,
                        actions = { actionsFor(n.id) },
                    ) }
                }
                for (gl in view.groups) key(gl.gr.id) {
                    val gr = gl.gr
                    GroupCard(
                        gl, view, ed, m, { toScreen(Offset(gl.x, gl.y)) }, { zoom }, gr.id in selection && mode != EdMode.SELECT, mode == EdMode.SELECT && gr.id in selection,
                        error = errors.keys.any { graph.inGroup(it, gr.id) },
                        onSelect = { tapItem(gr.id) },
                        onMove = { d -> moveItem(gr.id, d) },
                        onMoveEnd = { moveEnd() },
                        onOpen = { open(gr.id) },
                        onWireStart = { k, input -> startWire(gr.id, k, input) },
                        onWireMove = { d -> wire = wire?.let { it.copy(end = it.end + d) } },
                        onWireEnd = { wire?.let { drop(it) }; wire = null },
                        onOutTap = { k -> gl.outs.firstOrNull { it.port.key == k }?.port?.targets?.firstOrNull()?.let { r -> tapOutput(r.node, r.key) } },
                        actions = { actionsFor(gr.id) },
                    )
                }
                for ((pl, id) in listOfNotNull(view.inCard?.let { it to SCOPE_IN }, view.outCard?.let { it to SCOPE_OUT })) key(id) {
                    PortCard(
                        pl, { toScreen(Offset(pl.x, pl.y)) }, { zoom },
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
                }
                if (prefs.nodeOutRanges && mode != EdMode.SELECT) view.nodes.firstOrNull { it.n.id == selOne }?.let { OutRangeLabels(it, outRanges, { zoom }, ::toScreen) }
                // the preview: a circle on the start of the previewed output's wire (tap: the preview goes)
                previewMark(graph, view)?.let { (vid, at) ->
                    PreviewMark(graph.view == vid, { toScreen(at) }, { zoom }) {
                        ed.setGraph(false) { g -> g.without(vid).copy(view = if (g.view == vid) null else g.view) }
                        if (lastView == vid) lastView = null
                    }
                }
                // a handle on every wire (the normal mode and the Adjust tool): on its upright part
                // drag = its lane; tap = the wire picked (the Delete button removes it). Curved wires: at their middle, tap only.
                if (mode == EdMode.NORMAL || (mode == EdMode.CONNECT && connTool == ConnTool.ADJUST)) {
                    for ((i, r) in routes.withIndex()) {
                        val l = r.l
                        val lane = wires.lanes[i]
                        val h = wires.handles[i]
                        val laneX by androidx.compose.runtime.rememberUpdatedState(lane?.x ?: h.x)
                        val on = selLink?.same(l) == true
                        // inset: the circles are targets, so they are bigger
                        val small = mode == EdMode.NORMAL && !on && insetFor == null
                        val tapped by androidx.compose.runtime.rememberUpdatedState<() -> Unit>({
                            val ins = insetFor
                            if (ins != null) {
                                // inset: into this wire, as if tapped on the wire itself
                                if (l.from != ins && l.to != ins) insetInto(l, ins, h)
                                insetFor = null
                            } else { selLink = if (selLink?.same(l) == true) null else l; selection = emptySet() }
                        })
                        Box(
                            Modifier.offset { val s = toScreen(h); androidx.compose.ui.unit.IntOffset((s.x - 11 * density).roundToInt(), (s.y - 11 * density).roundToInt()) }.size(22.dp)
                                .pointerInput(l.from, l.out, l.to, l.input) {
                                    detectTapGestures { tapped() }
                                }
                                .pointerInput(l.from, l.out, l.to, l.input, lane != null) {
                                    if (lane == null) return@pointerInput
                                    detectDragGestures(
                                        onDragStart = { selLink = l; selection = emptySet(); laneDrag = l to laneX },
                                        onDragEnd = { laneDrag?.let { (ll, x0) -> val x = if (grid) Math.round(x0 / (GRID / 10f)) * (GRID / 10f) else x0; ed.setGraph(false) { g -> g.copy(links = g.links.map { if (it.same(ll)) it.copy(lane = x) else it }) } }; laneDrag = null },
                                        onDragCancel = { laneDrag = null },
                                    ) { ch, d -> ch.consume(); laneDrag = laneDrag?.let { it.first to it.second + d.x / (density * zoom) } }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.size(if (on) 14.dp else if (small) 8.dp else 11.dp).clip(CircleShape).background(if (on) YELLOW else MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .border(if (small) 1.dp else 1.5.dp, if (small) YELLOW.copy(alpha = 0.6f) else YELLOW, CircleShape),
                            )
                        }
                    }
                }
                wire?.let { w ->
                    Canvas(Modifier.fillMaxSize()) {
                        val c = typeColor(w.type)
                        val (a, b) = if (w.src != null) w.anchor to w.end else w.end to w.anchor
                        // the edges the wire leaves / enters ([NodeSides]): from the cards' sides
                        val vv = viewNow()
                        val aSide = (w.src as? Src.Real)?.takeIf { it.alt }?.let { vv.node(it.node)?.altOut } ?: NodeSides.RIGHT
                        val bSide = (w.dst as? Dst.Real)?.let { d -> vv.node(d.node)?.let { if (d.alt) it.altIn ?: it.inSide else it.inSide } } ?: NodeSides.LEFT
                        val own = setOfNotNull((w.src as? Src.Real)?.node, (w.dst as? Dst.Real)?.node).mapNotNull { graph.shownAs(it, sc) }.toSet()
                        val (look, corners) = vv.between(a, b, style, aSide, bSide, own = own)
                        val strands = (w.src as? Src.Real)?.let { s -> strandsOf(NodeCompiler.outType(graph, s.node, s.out)) { com.subspace.stickerlab.anim.NodeWidths(graph, ed::prop).output(s.node, s.out) } } ?: 1
                        drawWire(corners, look, c, c, density * zoom, ::toScreen, null, strands = strands, gap = between)
                    }
                }
                target?.at?.let { at ->
                    val field = overKey?.let { d -> view.node(d.node)?.fieldRect(d.input) }
                    Canvas(Modifier.fillMaxSize()) {
                        val k = density * zoom
                        field?.let { r ->
                            val a = toScreen(r.topLeft); val sz = androidx.compose.ui.geometry.Size(r.width * k, r.height * k)
                            val round = androidx.compose.ui.geometry.CornerRadius(5f * k)
                            drawRoundRect(WIRE_OVER.copy(alpha = 0.22f), a, sz, round)
                            drawRoundRect(WIRE_OVER, a, sz, round, androidx.compose.ui.graphics.drawscope.Stroke(2f * density))
                        }
                        val p = toScreen(at)
                        drawCircle(WIRE_OVER.copy(alpha = 0.35f), 14f * density, p)
                        drawCircle(WIRE_OVER, 9f * density, p, style = androidx.compose.ui.graphics.drawscope.Stroke(2.5f * density))
                    }
                }
                // where a wire can be let go, one under the other at the right: a new node on it (one newly drawn), an output's preview
                wire?.let { w ->
                    val add = w.fresh && (w.src is Src.Real || w.dst is Dst.Real)
                    if (add) DropZone(Icons.Filled.Add, "Drop the wire here to add a node on it", GREEN, DROP_ZONE, 0f, inAddZone(toScreen(w.end)), Modifier.align(Alignment.TopEnd))
                    if (w.src is Src.Real) DropZone(
                        Icons.Filled.Visibility, "Drop an output here to preview it", YELLOW, DROP_ZONE * PREVIEW_ZONE_SCALE, PREVIEW_ZONE_Y,
                        inPreviewZone(toScreen(w.end)), Modifier.align(Alignment.TopEnd),
                    )
                }
                // what is edited, small at the top center (under the big sockets: they are drawn after it):
                // the selected node's (or group's) name; none: the group shown, else the element's
                Text(
                    selection.singleOrNull()?.let { id -> graph.node(id)?.let { NodeLib.of(it)?.label } ?: graph.group(id)?.name }
                        ?: sc?.let { graph.group(it)?.name } ?: elNow?.name?.takeIf { it.isNotBlank() } ?: "Nodes",
                    fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp, start = 100.dp, end = 100.dp),
                )
                // ViewButtons: the modes (top left), fit and view options (top right)
                Row(Modifier.align(Alignment.TopStart).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NodeViewButton(Icons.Filled.SelectAll, "Selection mode (Box / Lasso)", accent, mode == EdMode.SELECT) { mode = if (mode == EdMode.SELECT) EdMode.NORMAL else EdMode.SELECT; selLink = null }
                    NodeViewButton(Icons.Filled.Cable, "Connection mode (Adjust / Cut / Junction / Jumper)", YELLOW, mode == EdMode.CONNECT) { mode = if (mode == EdMode.CONNECT) EdMode.NORMAL else EdMode.CONNECT }
                }
                // (hidden while a new wire is held: the add corner is there)
                if (wire?.fresh != true) Row(Modifier.align(Alignment.TopEnd).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NodeViewButton(Icons.Filled.FitScreen, "Fit all", MaterialTheme.colorScheme.onSurface, false) { fit() }
                    // what is selected: its actions; a wire (or the connection mode): the wires'
                    if (mode == EdMode.CONNECT || selLink != null) WireActions(
                        graph, ed, onAutoSpace = { ed.setGraph(false) { autoSpace(viewNow()) } }, selLink = selLink, onJoint = ::jointIn, onJump = ::jumpIn, onDisconnect = { deleteSelection() },
                    ) else NodeViewButton(Icons.Filled.MoreHoriz, "Node actions", MaterialTheme.colorScheme.onSurface, false) {
                        actionReq = ActionReq(
                            selection.singleOrNull()?.let { id -> graph.node(id)?.let { NodeLib.of(it)?.label } ?: graph.group(id)?.name } ?: "Node actions",
                            { selection.firstOrNull()?.let { actionsFor(it) }.orEmpty() + NodeAction("Prefab", Icons.Filled.BookmarkAdd, group = 10, compact = true) { onSave() } },
                            clipboard = true,
                        )
                    }
                }
                // ---- the big sockets ----
                val sockDrag = SockDrag(
                    finger = { wire?.let(::fingerOf) }, fits = { f -> wire?.let { fieldFits(it, f) } != false },
                    onStart = { f -> startWire(f.item, f.key, f.input) },
                    onMove = { p -> wire = wire?.copy(end = toWorld(p - canvasRoot)) },
                    onEnd = { wire?.let { drop(it) }; wire = null },
                )
                fun cardTitle(id: String) = graph.group(id)?.name ?: graph.node(id)?.let { n -> n.title(NodeLib.of(n)?.label ?: "") } ?: ""
                // the dock: the selected card's; while a wire is held it stays as it was (grabbing a socket selects its card)
                val docked = remember { arrayOf<List<SockField>>(emptyList()) }
                var dockH by remember { mutableStateOf(0) }
                if (wire == null) docked[0] = selection.singleOrNull()?.takeIf { prefs.nodeDock }?.let { sockFields(view, it) }.orEmpty()
                if (docked[0].isNotEmpty() && rampFor == null) SockDock(
                    cardTitle(docked[0].first().item), docked[0], spots, sockDrag, wireHeld,
                    Modifier.align(Alignment.BottomCenter).padding(6.dp).fillMaxWidth().onSizeChanged { dockH = it.height },
                )
                // the pan corner (bottom right, above the dock): one finger moves the view from there, whatever the mode
                if (prefs.nodePanZone && rampFor == null) PanZone(
                    Modifier.align(Alignment.BottomEnd).padding(bottom = if (docked[0].isNotEmpty()) (dockH / density).dp + 12.dp else 0.dp),
                ) { pan += it }
                // a wire held over a card for a moment: that card's sockets that can take it, at the top (until the wire is let go)
                var heldCard by remember { mutableStateOf<String?>(null) }
                val under = wire?.takeIf { prefs.nodeHoldFields && !spots.over(fingerOf(it)) }?.let { w ->
                    val own = ownCard(w)
                    view.boxes().entries.lastOrNull { (id, r) -> id != own && id != SCOPE_IN && id != SCOPE_OUT && r.inflate(10f).contains(w.end) }?.key
                }
                LaunchedEffect(under) {
                    if (under == null || under == heldCard) return@LaunchedEffect
                    kotlinx.coroutines.delay(HOLD_FIELDS_MS)
                    wire?.let { spots.cameUp(fingerOf(it), 24f * density) }
                    heldCard = under
                }
                LaunchedEffect(wireHeld) { if (!wireHeld) heldCard = null }
                var topH by remember { mutableStateOf(0) }
                wire?.let { w ->
                    val id = heldCard ?: return@let
                    val fields = sockFields(view, id).filter { it.input == (w.src != null) }
                    if (fields.isEmpty()) return@let
                    // between the corners (preview, add node), which stay free
                    SockPanel(SockSpots.TOP, spots, Modifier.align(Alignment.TopCenter).padding(top = 6.dp, start = 66.dp, end = 66.dp).fillMaxWidth().onSizeChanged { topH = it.height }) {
                        Text(
                            cardTitle(id) + if (w.src != null) " · inputs" else " · outputs", fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp, bottom = 3.dp),
                        )
                        key(id) { SockRow(SockSpots.TOP, fields, spots, sockDrag, true, Alignment.Center, Modifier.fillMaxWidth()) }
                    }
                }
                // what the held wire would go to (nothing near: what it comes from), at the top left under the modes and the big sockets
                if (prefs.nodeWireName) wire?.let { w ->
                    val (name, card, type) = wireName(view, w, target)
                    WireName(
                        name, card, type, target != null,
                        Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = maxOf(48f, if (heldCard != null) topH / density + 12f else 0f).dp),
                    )
                }
                rampFor?.let { id ->
                    if (graph.node(id) == null) { rampFor = null; return@let }
                    RampEditor(id, ed, m, onDone = { rampFor = null }, modifier = Modifier.align(Alignment.BottomCenter))
                }
                popupReq?.let { r ->
                    androidx.activity.compose.BackHandler { popupReq = null }
                    NodePropertyPopup(
                        r.title ?: "Node", r.actions(), landscape,
                        onOpenPanel = { actionReq = r; popupReq = null }, onClose = { popupReq = null }, from = r.from,
                    )
                }
            }
        }
    }
    }
    // a card's or the toolbar's actions: a hover panel over the node editor (kept while it slides away)
    var lastAct by remember { mutableStateOf<ActionReq?>(null) }
    actionReq?.let { lastAct = it }
    lastAct?.let { r ->
        com.subspace.stickerlab.ui.common.HoverPanel(
            visible = actionReq != null, onClose = { actionReq = null }, modifier = modifier,
            header = {
                // the title, renaming it right beside it
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(r.title ?: "Node actions", fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    for (a in r.actions().filter { it.inTitle }) IconAction(a, Modifier.padding(start = 6.dp).width(36.dp)) { actionReq = null; a.run() }
                }
                // switches (the node on / off) at the top right
                for (a in r.actions().filter { it.toggle }) androidx.compose.material3.Switch(a.on, { a.run() }, Modifier.scale(0.8f))
            },
        ) {
            ActionsBody(r.actions(), onDismiss = { actionReq = null })
            if (r.clipboard) ClipboardList(onPaste = { paste(it); actionReq = null })
        }
    }
    // what a Source or Setting value node is from: the same selector as the Mask's
    var lastSource by remember { mutableStateOf<String?>(null) }
    sourceFor?.let { lastSource = it }
    lastSource?.let(graph::node)?.let { n ->
        com.subspace.stickerlab.ui.common.HoverPanel(
            visible = sourceFor != null, onClose = { sourceFor = null }, modifier = modifier,
            header = { Text(if (n.type == com.subspace.stickerlab.anim.SourceNodes.SETTING) "Which setting" else "What it is from", fontSize = 16.sp, fontWeight = FontWeight.Medium) },
        ) { NodeSourcePick(n, m, elId, doc, { nm, live -> ed.change(live) { _, _ -> nm } }, commit) }
    }
    // the add menu: a hover panel over the node editor (kept while it slides away)
    var lastAdd by remember { mutableStateOf<AddReq?>(null) }
    addReq?.let { lastAdd = it }
    lastAdd?.let { req ->
        AddNodePanel(
            visible = addReq != null,
            fromType = req.from?.let { (n, o) -> NodeCompiler.outType(graph, n, o) }
                ?: req.into?.let { (n, k) -> graph.node(n)?.let { NodeLib.of(it)?.input(k)?.type } ?: ST.ANY }
                ?: req.wire?.let { NodeCompiler.outType(graph, it.from, it.out) },
            intoInput = req.into != null,
            onPick = { def -> addNode(def, req); addReq = null },
            onDismiss = { if (addReq != null) { addReq = null; if (req.from != null || req.into != null) commit() } },
            modifier = modifier,
            height = dockHeight ?: (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * (if (landscape) 1f else heightFrac)).dp,
        )
    }
    deleteAsk?.let { items ->
        val n = junctionsWired(graph, items).size
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleteAsk = null },
            title = { Text(if (n == 1) "Delete the junction" else "Delete $n junctions", fontSize = 16.sp) },
            text = { Text("Keep its connections (what comes in goes on straight to where it went out), or delete them as well?", fontSize = 13.sp) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    deleteAsk = null; selection = emptySet()
                    ed.change(false) { mm, g -> deleted(mm, g, items, bridge = true) }
                }) { Text("Keep connections") }
            },
            dismissButton = {
                Row {
                    androidx.compose.material3.TextButton(onClick = { deleteAsk = null }) { Text("Cancel") }
                    androidx.compose.material3.TextButton(onClick = {
                        deleteAsk = null; selection = emptySet()
                        ed.change(false) { mm, g -> deleted(mm, g, items) }
                    }) { Text("Delete them", color = MaterialTheme.colorScheme.error) }
                }
            },
        )
    }
    exposeFor?.let { id ->
        val n = graph.node(id)
        if (n == null) { exposeFor = null; return@let }
        ExposeDialog(n, graph, ed, onDismiss = { exposeFor = null })
    }
    nameNodeFor?.let { id ->
        val nd = graph.node(id)
        if (nd == null) { nameNodeFor = null; return@let }
        RenameDialog(nd.name, "Name this node", "Empty: back to \"${NodeLib.of(nd)?.label ?: nd.type}\"", onDone = { name ->
            nameNodeFor = null
            if (name != null) ed.setGraph(false) { g -> g.copy(nodes = g.nodes.map { if (it.id == id) it.copy(name = name.trim()) else it }) }
        })
    }
    renameFor?.let { id ->
        val gr = graph.group(id)
        if (gr == null) { renameFor = null; return@let }
        RenameDialog(gr.name, onDone = { name -> renameFor = null; if (name != null && name.isNotBlank()) ed.setGraph(false) { g -> g.copy(groups = g.groups.map { if (it.id == id) it.copy(name = name.trim()) else it }) } })
    }
}

/** Asks a group's (or node's) new name. */
@Composable
internal fun RenameDialog(name: String, title: String = "Rename group", hint: String? = null, onDone: (String?) -> Unit) {
    var text by remember { mutableStateOf(name) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text(title, fontSize = 16.sp) },
        text = { com.subspace.stickerlab.ui.common.SelectAllField(text, { text = it }, open = true, onSubmit = { onDone(text) }, label = { Text("Name") }, supportingText = hint?.let { { Text(it) } }) },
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
        title = { Text("Inputs of the effect", fontSize = 16.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "${NodeLib.of(n)?.label ?: n.type}: these values become settings of the effect, next to Edit nodes (and can be animated and linked there).",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp),
                )
                if (list.isEmpty() && n.type !in com.subspace.stickerlab.anim.SourceNodes.TYPES) Text("Nothing to show: its inputs are linked or have no value of their own.", fontSize = 12.sp)
                if (n.type in com.subspace.stickerlab.anim.SourceNodes.TYPES) {
                    val key = com.subspace.stickerlab.anim.SourceNodes.input(n.id); val on = key in graph.exposed
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { ed.setGraph(false) { it.withExposed(key, !on) } }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(typeColor(ST.IMAGE)))
                        Text("What it is from", fontSize = 13.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
                        androidx.compose.material3.Switch(on, { v -> ed.setGraph(false) { it.withExposed(key, v) } }, Modifier.scale(0.75f))
                    }
                }
                for ((key, sp) in list) {
                    val (sock, part) = sp
                    val on = key in graph.exposed
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { ed.setGraph(false) { it.withExposed(key, !on) } }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(typeColor(sock.type)))
                        Text(sock.label + when (part) { 0 -> " X"; 1 -> " Y"; 2 -> " Z"; 3 -> " W"; else -> "" }, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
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
                OutlinedTextField(name, { name = it }, singleLine = true, keyboardOptions = com.subspace.stickerlab.ui.common.submitOptions(), keyboardActions = com.subspace.stickerlab.ui.common.submitActions({ if (name.isNotBlank()) onSave(name) }), label = { Text("Name") })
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

/**
 * The pan corner: a quarter circle in the canvas's bottom right corner. One finger put down in it moves
 * the view at once ([onPan]), over nodes, with a drawing tool or with panning set to two fingers; a
 * second finger makes it the canvas's pan / zoom.
 */
@Composable
private fun PanZone(modifier: Modifier, onPan: (Offset) -> Unit) {
    val move by rememberUpdatedState(onPan)
    var held by remember { mutableStateOf(false) }
    val col = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(topStart = 104.dp)
    Box(
        modifier.size(104.dp).clip(shape)
            .background(col.copy(alpha = if (held) 0.26f else 0.10f)).border(1.5.dp, col.copy(alpha = if (held) 1f else 0.45f), shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // ours: no tap or stroke of the canvas under it
                    down.consume()
                    held = true
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            // (consumed when let go too: not a tap on the canvas)
                            if (!ch.pressed) { ch.consume(); break }
                            if (CanvasFingers.count > 1) break
                            val d = ch.position - ch.previousPosition
                            ch.consume()
                            if (d != Offset.Zero) move(d)
                        }
                    } finally { held = false }
                }
            },
    ) {
        Icon(Icons.Filled.OpenWith, "Move the view with one finger", Modifier.align(Alignment.BottomEnd).padding(end = 22.dp, bottom = 22.dp).size(28.dp), tint = col.copy(alpha = if (held) 1f else 0.6f))
    }
}

/** A bubble at the canvas's right edge to let a wire go in: a circle [radius] (dp) big around [y] (dp) on the edge; [over] = the wire is over it. */
@Composable
private fun DropZone(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, color: Color, radius: Float, y: Float, over: Boolean, modifier: Modifier) {
    val rad by androidx.compose.animation.core.animateFloatAsState(if (over) radius * 1.13f else radius, label = "zone")
    val col = if (over) color else color.copy(alpha = 0.7f)
    Box(modifier.size((radius * 1.13f).dp, (y + radius * 1.13f).dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val r = rad * density
            val at = Offset(this.size.width, y * density)
            clipRect {
                drawCircle(col.copy(alpha = if (over) 0.30f else 0.14f), r, at)
                drawCircle(col, r, at, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f * density))
            }
        }
        val s = if (over) 24f else 20f
        // (in the middle of what is seen of the circle)
        Icon(
            icon, label,
            Modifier.align(Alignment.TopEnd).padding(top = (if (y == 0f) radius * 0.42f - s / 2 else y - s / 2).dp, end = (radius * 0.42f - s / 2).dp).size(s.dp), tint = col,
        )
    }
}

/** ViewButton of the node canvas: a round button floating over it; [on] = its mode is on (filled). */
@Composable
private fun NodeViewButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, color: Color, on: Boolean, onClick: () -> Unit) {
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

private fun wireIcon(style: Int) = when (style) {
    NodeGraph.WIRE_CURVED -> Icons.Filled.Gesture; NodeGraph.WIRE_STRAIGHT -> Icons.Filled.Polyline; NodeGraph.WIRE_DIAGONAL -> Icons.Filled.CallMade; else -> Icons.Filled.Route
}

/** The selected wire's shape: a button with its name, a dropdown of the shapes (or the canvas's, as the other wires). */
@Composable
private fun WireShapeButton(graph: NodeGraph, l: GLink, onJoint: () -> Unit, onJump: () -> Unit, onAll: (Int) -> Unit, onStyle: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val cur = graph.links.firstOrNull { it.same(l) }?.style ?: -1
    val shown = graph.styleOf(graph.links.firstOrNull { it.same(l) } ?: l)
    Box {
        androidx.compose.material3.TextButton(onClick = { open = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp), modifier = Modifier.height(36.dp)) {
            Icon(wireIcon(shown), "Wire shape: " + NodeGraph.WIRE_NAMES[shown.coerceIn(NodeGraph.WIRE_NAMES.indices)], Modifier.size(18.dp))
            Text("▾", fontSize = 10.sp, maxLines = 1)
        }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem(text = { Text("Make a joint", fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Filled.Commit, null, Modifier.size(18.dp), tint = YELLOW) }, onClick = { open = false; onJoint() })
            DropdownMenuItem(text = { Text("Make a jump", fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Filled.Bolt, null, Modifier.size(18.dp), tint = YELLOW) }, onClick = { open = false; onJump() })
            androidx.compose.material3.HorizontalDivider()
            NodeGraph.WIRE_NAMES.forEachIndexed { i, name ->
                DropdownMenuItem(
                    text = { Text((if (cur == i) "● " else "") + name, fontSize = 13.sp) },
                    leadingIcon = { Icon(wireIcon(i), null, Modifier.size(18.dp)) },
                    onClick = { open = false; onStyle(i) },
                )
            }
            DropdownMenuItem(
                text = { Text((if (cur !in NodeGraph.WIRE_NAMES.indices) "● " else "") + "As the other wires (${NodeGraph.WIRE_NAMES[graph.lineStyle.coerceIn(NodeGraph.WIRE_NAMES.indices)]})", fontSize = 13.sp) },
                onClick = { open = false; onStyle(-1) },
            )
            // the canvas's type: every wire, and the nodes' corners with them
            DropdownMenuItem(
                text = { Text("Use ${NodeGraph.WIRE_NAMES[shown.coerceIn(NodeGraph.WIRE_NAMES.indices)]} for all wires and nodes", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Filled.SelectAll, null, Modifier.size(18.dp)) },
                onClick = { open = false; onAll(shown) },
            )
        }
    }
}

/** The connection mode's "…": how wires are drawn, spacing them, the wire picked. */
@Composable
private fun WireActions(graph: NodeGraph, ed: NodeEd, onAutoSpace: () -> Unit, selLink: GLink?, onJoint: () -> Unit, onJump: () -> Unit, onDisconnect: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        NodeViewButton(Icons.Filled.MoreHoriz, "Wire actions", YELLOW, open) { open = true }
        if (open) ActionsMenu(
            listOf(
                NodeAction("Make a joint in it", Icons.Filled.Commit, YELLOW, enabled = selLink != null) { onJoint() },
                NodeAction("Make a jump of it", Icons.Filled.Bolt, YELLOW, enabled = selLink != null) { onJump() },
                NodeAction("Diagonal (curved around cards)", Icons.Filled.CallMade, on = graph.lineStyle == NodeGraph.WIRE_DIAGONAL) { ed.setGraph(false) { it.copy(lineStyle = NodeGraph.WIRE_DIAGONAL) } },
                NodeAction("Rounded orthogonal", Icons.Filled.Route, on = graph.lineStyle == NodeGraph.WIRE_ROUNDED) { ed.setGraph(false) { it.copy(lineStyle = NodeGraph.WIRE_ROUNDED) } },
                NodeAction("Curved bezier", Icons.Filled.Gesture, on = graph.lineStyle == NodeGraph.WIRE_CURVED) { ed.setGraph(false) { it.copy(lineStyle = NodeGraph.WIRE_CURVED) } },
                NodeAction("Straight", Icons.Filled.Polyline, on = graph.lineStyle == NodeGraph.WIRE_STRAIGHT) { ed.setGraph(false) { it.copy(lineStyle = NodeGraph.WIRE_STRAIGHT) } },
                // the slant of the wires' upright parts (where there is room): tap for the next
                NodeAction(
                    "Sloped: " + if (graph.wireSlope <= 0f) "off" else "${graph.wireSlope.toInt()}°", Icons.Filled.Polyline, on = graph.wireSlope > 0f,
                ) { ed.setGraph(false) { g -> g.copy(wireSlope = SLOPES[(SLOPES.indexOf(g.wireSlope).coerceAtLeast(0) + 1) % SLOPES.size]) } },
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

/** The name of a held wire's end: the field it would go to ([over]), else the one it comes from; its [card] and [type] under it. */
@Composable
private fun WireName(name: String, card: String, type: ST, over: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier.widthIn(max = 220.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f))
            .border(if (over) 2.dp else 1.dp, if (over) WIRE_OVER else MaterialTheme.colorScheme.outlineVariant, shape).padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(typeColor(type)))
            Text((if (over) "→ " else "From ") + name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        val kind = when (type) { ST.FLOAT -> "number"; ST.ANY -> "any"; else -> type.name.lowercase() }
        Text("$card · $kind", fontSize = 10.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A switch of the canvas's "…" menu: its short [name], what it does ([help]), whether it is on and what a tap makes of the settings. */
private class CanvasSwitch(
    val name: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val help: String,
    val on: (com.subspace.stickerlab.data.AppSettings) -> Boolean, val flip: (com.subspace.stickerlab.data.AppSettings) -> com.subspace.stickerlab.data.AppSettings,
)

private class CanvasSwitches(val title: String, val tint: Color, val all: List<CanvasSwitch>)

private val CANVAS_SWITCHES by lazy {
    listOf(
        CanvasSwitches("Show", Color(0xFFB69DF8), listOf(
            CanvasSwitch("Previews", Icons.Filled.Image, "Pictures of their results over the nodes", { it.nodePreviews }) { it.copy(nodePreviews = !it.nodePreviews) },
            CanvasSwitch("Ranges", Icons.Filled.Straighten, "The output ranges of the selected node", { it.nodeOutRanges }) { it.copy(nodeOutRanges = !it.nodeOutRanges) },
            CanvasSwitch("Field name", Icons.Filled.Cable, "While a wire is held, the field it would go to by name, at the top left", { it.nodeWireName }) { it.copy(nodeWireName = !it.nodeWireName) },
            CanvasSwitch("Sockets", Icons.Filled.ViewAgenda, "Big sockets at the sides for the selected node", { it.nodeDock }) { it.copy(nodeDock = !it.nodeDock) },
        )),
        CanvasSwitches("Touch", Color(0xFF64B5F6), listOf(
            CanvasSwitch("Hold", Icons.Filled.TouchApp, "Big sockets of a node a wire is held over", { it.nodeHoldFields }) { it.copy(nodeHoldFields = !it.nodeHoldFields) },
            CanvasSwitch("2 fingers", Icons.Filled.OpenWith, "Only two fingers pan the canvas", { it.twoFingerPan }) { it.copy(twoFingerPan = !it.twoFingerPan) },
            CanvasSwitch("Pan pad", Icons.Filled.Gesture, "A corner of the canvas that pans with one finger", { it.nodePanZone }) { it.copy(nodePanZone = !it.nodePanZone) },
        )),
        CanvasSwitches("Edit", Color(0xFF81C784), listOf(
            CanvasSwitch("Snap", Icons.Filled.GridOn, "Nodes snap to the grid", { it.nodeGrid }) { it.copy(nodeGrid = !it.nodeGrid) },
            CanvasSwitch("Make room", Icons.Filled.Login, "Inserting a node moves the nodes before it", { it.nodeInsertMoves }) { it.copy(nodeInsertMoves = !it.nodeInsertMoves) },
            CanvasSwitch("Close gap", Icons.Filled.Delete, "Deleting a node moves the nodes before it up", { it.nodeDeleteMoves }) { it.copy(nodeDeleteMoves = !it.nodeDeleteMoves) },
            CanvasSwitch("Keep joint", Icons.Filled.Commit, "Deleting a node leaves a joint in its wire", { it.nodeDeleteJoint }) { it.copy(nodeDeleteJoint = !it.nodeDeleteJoint) },
        )),
    )
}

/** The canvas's "…" menu: its switches as tiles in three columns, boxed by kind; it stays open, and says below what the one tapped last does. */
@Composable
private fun CanvasMenu(open: Boolean, prefs: com.subspace.stickerlab.data.AppSettings, update: ((com.subspace.stickerlab.data.AppSettings) -> com.subspace.stickerlab.data.AppSettings) -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.DropdownMenu(open, onDismiss, shape = RoundedCornerShape(18.dp)) {
        var last by remember { mutableStateOf<CanvasSwitch?>(null) }
        Column(Modifier.width(264.dp).padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (kind in CANVAS_SWITCHES) ActionBox(kind.title, kind.tint, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (row in kind.all.chunked(3)) Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (s in row) LabeledAction(NodeAction(s.name, s.icon, kind.tint, on = s.on(prefs)) {}, Modifier.weight(1f)) { last = s; update(s.flip) }
                        repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
            Text(
                last?.let { it.help + if (it.on(prefs)) ": on" else ": off" } ?: "Tap a tile to switch it",
                fontSize = 11.sp, lineHeight = 13.sp, minLines = 2, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            )
        }
    }
}

/** A grip: 3 × 2 dots, to show that what it sits on can be dragged. */
@Composable
internal fun GripDots(color: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(width = 10.dp, height = 16.dp)) {
        val r = 1.4.dp.toPx()
        for (col in 0 until 2) for (row in 0 until 3) {
            drawCircle(color.copy(alpha = 0.8f), r, Offset(size.width * (0.25f + col * 0.5f), size.height * (1f / 6f + row / 3f)))
        }
    }
}

/**
 * The add menu, a hover panel over the node editor ([height], as the add-effect menu over the
 * bottom panel): the title with the search, the categories in two rows, the nodes as tiles in two
 * columns ("?" = what one does). [fromType]: opened from a wire (out of an output, or into an
 * input when [intoInput]): a first tab "Recommended" with the usual nodes for it ([recommendedNodes])
 * and the others of its type; the other tabs stay as they are, what takes the wire outlined.
 */
@Composable
internal fun AddNodePanel(
    visible: Boolean,
    fromType: ST?,
    intoInput: Boolean,
    onPick: (NodeDef) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier,
    height: androidx.compose.ui.unit.Dp,
) {
    fun fitOf(d: NodeDef, t: ST) = if (intoInput) nodeFitOut(d, t) else nodeFit(d, t)
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf(NodeCat.INPUT) }
    // opened from a wire dropped on the canvas: on the tab with what goes with it
    var usualTab by remember { mutableStateOf(true) }
    LaunchedEffect(visible) { if (visible) { query = ""; usualTab = true } }
    val usualOn = usualTab && fromType != null
    com.subspace.stickerlab.ui.common.HoverPanel(
        visible = visible, onClose = onDismiss, modifier = modifier, height = height,
        header = {
            Text("Add node", fontSize = 16.sp, fontWeight = FontWeight.Medium)
            MenuSearchField(query, { query = it }, "Search nodes", Modifier.weight(1f).padding(horizontal = 8.dp))
        },
        subHeader = {
            if (query.isBlank()) {
                // the categories in two rows (scrolling together when they do not fit)
                val cats = NodeCat.entries.filter { c -> NodeLib.all.any { it.cat == c && it.id != NodeLib.OUTPUT } }
                val half = (cats.size + 1) / 2
                Column(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((r, rowCats) in listOf(cats.take(half), cats.drop(half)).withIndex()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (r == 0 && fromType != null) TabChip(Icons.Filled.Star, RECOMMENDED, FIT_GREEN, usualOn) { usualTab = true }
                        for (c in rowCats) {
                            val (icon, label) = catChip(c)
                            TabChip(icon, label, catLight(c), c == cat && !usualOn) { cat = c; usualTab = false }
                        }
                    }
                }
            }
        },
    ) {
        val nodes = NodeLib.all.filter { it.id != NodeLib.OUTPUT }
        // searching: those called so first, then those only described so
        val list = if (query.isBlank()) nodes.filter { it.cat == cat } else remember(query) {
            val rank = MenuIndex.nodes.find(query)
            nodes.map { it to rank(it) }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
        }
        if (list.isEmpty()) Text("No node matches.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
        val usual = usualOn && query.isBlank()
        // the category's nodes under their sub-headings
        val sections: List<Pair<String?, List<NodeDef>>> = when {
            usual -> recommendedNodes(fromType!!, intoInput).let { first ->
                val rest = NodeLib.all.filter { it.id != NodeLib.OUTPUT && it !in first && fitOf(it, fromType) == NodeFit.FIT }
                listOf(null to first, "More that fit" to rest).filter { it.second.isNotEmpty() }
            }
            query.isBlank() -> nodeSections(cat)
            else -> listOf(null to list)
        }
        Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for ((sub, nodes) in sections) {
                if (sub != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Text(sub.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = if (usual) FIT_GREEN else catLight(cat))
                    Box(Modifier.padding(start = 6.dp).weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)))
                }
                for (four in nodes.chunked(ADD_COLUMNS)) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (d in four) key(d.id) {
                        val fit = fromType?.let { fitOf(d, it) }
                        Box(Modifier.weight(1f)) {
                            AddNodeBox(d, showCat = query.isNotBlank() || usual, fit = fit) { onPick(d) }
                        }
                    }
                    repeat(ADD_COLUMNS - four.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private const val RECOMMENDED = "Recommended"
private const val SWATCH_ALPHA = 0.5f
private const val ADD_COLUMNS = 4
private const val ART_ALPHA = 0.7f

/** One tab of the add menu. */
@Composable
private fun TabChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, light: Color, on: Boolean, onClick: () -> Unit) = Row(
    Modifier.navTab(on, true, Color.Transparent, light)
        .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(icon, null, Modifier.size(16.dp), tint = light)
    Text(label, fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = light.copy(alpha = if (on) 1f else 0.75f), modifier = Modifier.padding(start = 4.dp))
}

/** The nodes usually put on a wire of type [t] (out of an output, or into an input when [into]): a joint first, then only what fits. */
internal fun recommendedNodes(t: ST, into: Boolean): List<NodeDef> {
    val ids = if (into) when (t) {
        ST.IMAGE -> listOf("element", NodeLib.PICTURE, com.subspace.stickerlab.data.Grabs.READ, NodeLib.EFFECTS, "blur", "filter", "noise", NodeLib.COLOR_RAMP, "glare", "motion_blur")
        ST.COLOR -> listOf("rgb", "mix_color", NodeLib.COLOR_RAMP, "combine_color", "hsv", "element", "noise")
        ST.VECTOR -> listOf("texcoord", "vector", "combine_xyz", com.subspace.stickerlab.anim.ExtraNodes.SWIZZLE, "vector_math", "mapping", "polar", "noise")
        ST.FLOAT -> listOf("value", "math", "time", "loop", "map_range", com.subspace.stickerlab.anim.NodeRanges.TYPE, "noise", "random_value", NodeLib.DEPTH)
        ST.MATRIX -> listOf(com.subspace.stickerlab.anim.MotionNodes.TRANSFORM, com.subspace.stickerlab.anim.MotionNodes.STACK)
        ST.ANY -> listOf("value", "rgb", "vector", "math", "mix_color", "element", "noise")
    } else when (t) {
        ST.IMAGE -> listOf(NodeLib.EFFECTS, "blur", "glare", "motion_blur", "relief", "filter", "mix_color", "alpha_over", "bright_contrast", "sample", com.subspace.stickerlab.data.Grabs.STORE)
        ST.COLOR -> listOf("mix_color", "color_key", "rgb_curves", "separate_color", NodeLib.COLOR_RAMP, "hsv", "bright_contrast", "set_alpha", com.subspace.stickerlab.anim.ExtraNodes.SWIZZLE)
        ST.VECTOR -> listOf("separate_xyz", com.subspace.stickerlab.anim.ExtraNodes.SWIZZLE, "vector_math", com.subspace.stickerlab.anim.NodeRanges.VTYPE, "mapping", "vector_rotate", "mix_vector", "noise", "sample")
        ST.FLOAT -> listOf("math", com.subspace.stickerlab.anim.NodeRanges.TYPE, "map_range", NodeLib.COLOR_RAMP, "mix_value", com.subspace.stickerlab.anim.FloatCurve.TYPE, "clamp", "combine_xyz", NodeLib.DEPTH_OUT)
        ST.MATRIX -> listOf(com.subspace.stickerlab.anim.MotionNodes.TRANSFORM, "vector_math", "mapping")
        ST.ANY -> listOf("math", "vector_math", "mix_color", NodeLib.COLOR_RAMP, "map_range", NodeLib.EFFECTS)
    }
    return (listOf(NodeLib.REROUTE) + ids).mapNotNull { NodeLib.def(it) }.filter { (if (into) nodeFitOut(it, t) else nodeFit(it, t)) != NodeFit.NONE }
}

private val FIT_GREEN = Color(0xFF4ADE80)
private val FIT_ORANGE = Color(0xFFFB923C)

/** How well a node takes a wire of a type: an input of that type, inputs that convert it, none that can take it. */
internal enum class NodeFit { FIT, CONNECTABLE, NONE }

/** An output of type [from] into an input of type [to] is converted (NodeCompiler): all are, but nothing into a matrix, and no matrix into an image. */
internal fun converts(from: ST, to: ST): Boolean = when {
    from == to || from == ST.ANY || to == ST.ANY -> true
    to == ST.MATRIX -> false
    from == ST.MATRIX -> to != ST.IMAGE
    else -> true
}

/** How well a node gives a wire into an input of type [t]: an output of that type, one that converts, none. */
internal fun nodeFitOut(d: NodeDef, t: ST): NodeFit = when {
    d.outs.isEmpty() -> NodeFit.NONE
    t == ST.ANY || d.outs.any { it.type == t || it.type == ST.ANY } -> NodeFit.FIT
    d.outs.any { converts(it.type, t) } -> NodeFit.CONNECTABLE
    else -> NodeFit.NONE
}

internal fun nodeFit(d: NodeDef, t: ST): NodeFit {
    val ins = d.ins.filter { !it.hidden }
    return when {
        ins.isEmpty() -> NodeFit.NONE
        t == ST.ANY || ins.any { it.type == t || it.type == ST.ANY } -> NodeFit.FIT
        ins.any { converts(t, it.type) } -> NodeFit.CONNECTABLE
        else -> NodeFit.NONE
    }
}

/**
 * One node of the add menu: a tile washed in its category's color with the node's icon, name and
 * "?" (what it does), its inputs' and outputs' types as dots along its bottom edge. Its outline is
 * gray; for a dropped wire ([fit]): green when it takes the wire's type, orange when it converts
 * it, gray when it can not take it.
 */
@Composable
internal fun AddNodeBox(d: NodeDef, showCat: Boolean, fit: NodeFit? = null, onClick: () -> Unit) {
    val cat = Color(d.cat.color)
    val shape = RoundedCornerShape(10.dp)
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val outline = when (fit) {
        NodeFit.FIT -> FIT_GREEN
        NodeFit.CONNECTABLE -> FIT_ORANGE
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    // a texture's own picture, faint behind the tile
    val swatch by androidx.compose.runtime.produceState(com.subspace.stickerlab.anim.NodeSwatches.cached(d)?.asImageBitmap(), d.id) {
        if (value == null && com.subspace.stickerlab.anim.NodeSwatches.has(d))
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { com.subspace.stickerlab.anim.NodeSwatches.of(d) }?.asImageBitmap()
    }
    // (in the color of its icon)
    val ink = lerp(nodeLook(d).color, MaterialTheme.colorScheme.onSurface, 0.2f).copy(alpha = ART_ALPHA)
    Box(Modifier.fillMaxWidth().height(52.dp)) {
        Box(
            Modifier.fillMaxSize().clip(shape)
                .background(Brush.linearGradient(0f to base, 0.38f to base, 1f to cat.copy(alpha = 0.28f), start = Offset(0f, 0f), end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)))
                .drawBehind {
                    // behind the name: a texture's own picture, else a drawing of what the node does
                    val im = swatch
                    if (im != null) {
                        // fills the tile, cut to its middle
                        val cut = (im.width * size.height / size.width).toInt().coerceIn(1, im.height)
                        drawImage(
                            im, srcOffset = androidx.compose.ui.unit.IntOffset(0, (im.height - cut) / 2), srcSize = androidx.compose.ui.unit.IntSize(im.width, cut),
                            dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()), alpha = SWATCH_ALPHA,
                        )
                    } else if (!com.subspace.stickerlab.anim.NodeSwatches.has(d)) nodeArt(d.id, ink)
                    // fainter where the name is
                    drawRect(Brush.linearGradient(0f to base.copy(alpha = 0.8f), 0.55f to base.copy(alpha = 0f), start = Offset(0f, size.height), end = Offset(size.width * 0.8f, size.height * 0.2f)))
                }
                .border(if (fit == null || fit == NodeFit.NONE) 1.dp else 1.5.dp, outline, shape)
                .clickable(onClick = onClick),
        ) {
            Icon(nodeLook(d).icon, null, Modifier.align(Alignment.TopStart).padding(start = 6.dp, top = 5.dp).size(17.dp), tint = lerp(nodeLook(d).color, Color.White, 0.25f))
            com.subspace.stickerlab.ui.common.InfoButton(d.desc, Modifier.align(Alignment.TopEnd))
            Column(Modifier.align(Alignment.BottomStart).padding(start = 6.dp, end = 4.dp, bottom = 5.dp)) {
                Text(d.label, fontSize = 11.sp * TILE_NAME, fontWeight = FontWeight.SemiBold, maxLines = 2, lineHeight = 12.sp * TILE_NAME, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (showCat) Text(catChip(d.cat).second, fontSize = 9.sp * TILE_NAME, lineHeight = 10.sp * TILE_NAME, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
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
    set: (elId: String, modId: String, Effect, Boolean) -> Unit,
    commit: () -> Unit,
    onColor: ColorOpener,
    open: Pair<String, String>?,
    onOpen: (Pair<String, String>?) -> Unit,
    modifier: Modifier = Modifier,
    dockHeight: androidx.compose.ui.unit.Dp? = null,
    dockResize: Modifier = Modifier,
    onSave: (Pair<String, String>) -> Unit = {},
    thumbs: androidx.compose.runtime.State<NodeThumbView>? = null,
    onThumbs: ((elId: String, modId: String, selected: String?) -> Unit)? = null,
    onThumbsGone: () -> Unit = {},
    /** The ranges beside the selected node's outputs: whose and what, and asking for a node's. */
    outRanges: androidx.compose.runtime.State<Pair<String, Map<String, String>>?>? = null,
    onOutRanges: (elId: String, modId: String, node: String?) -> Unit = { _, _, _ -> },
    onPanelTop: (Float) -> Unit = {},
    /** The editor closed while previewing a node: the preview of Node effect (element, effect) is switched off. */
    onPreviewOff: (elId: String, modId: String) -> Unit = { _, _ -> },
    /** The side preview: what it shows (element, effect, node) and its switch. */
    side: Triple<String, String, String>? = null,
    onSide: (Triple<String, String, String>?) -> Unit = {},
) {
    val (elId, modId) = open ?: return
    val mod = doc.element(elId)?.mods?.firstOrNull { it.id == modId && it.type == com.subspace.stickerlab.data.EffectType.NODE_FX }
    if (mod == null || selectedId != elId) { LaunchedEffect(Unit) { onOpen(null) }; return }
    val modNow by rememberUpdatedState(mod)
    DisposableEffect(elId, modId) {
        onDispose {
            onThumbsGone()
            // closed: the preview stops, the effect draws its Output again
            if (modNow.graph?.view != null) onPreviewOff(elId, modId)
        }
    }
    NodeEditor(
        mod, elId, doc, { nm, live -> set(elId, modId, nm, live) }, commit, onColor, onClose = { onOpen(null) }, onSave = { onSave(elId to modId) }, modifier = modifier,
        dockHeight = dockHeight, dockResize = dockResize,
        thumbs = thumbs?.value ?: NodeThumbView(), onThumbs = onThumbs?.let { f -> { sel -> f(elId, modId, sel) } }, onTop = onPanelTop,
        outRanges = outRanges, onOutRanges = { onOutRanges(elId, modId, it) },
        sideNode = side?.takeIf { it.first == elId && it.second == modId }?.third,
        onSideNode = { node -> onSide(node?.let { Triple(elId, modId, it) }) },
    )
}

/** Provides [LocalNodeEditor] (see [NodeEditorHost]). */
@Composable
internal fun ProvideNodeEditor(onOpen: (Pair<String, String>) -> Unit, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNodeEditor provides { el, mod -> onOpen(el to mod) }, content = content)
}

/**
 * The nodes' pictures over their cards ([NodeThumbView]): a small still of each, the selected
 * node's bigger (and, when it is a loop, playing over [loopMs]). Taps pass through to the canvas.
 */
@Composable
private fun NodeThumbsLayer(nodes: List<NodeLayout>, thumbs: NodeThumbView, selected: String?, zoom: () -> Float, toScreen: (Offset) -> Offset, loopMs: Long) {
    if (thumbs.stills.isEmpty() && thumbs.live == null) return
    val density = LocalDensity.current.density
    val live = thumbs.live?.takeIf { it.first == selected }?.second
    var tick by remember { mutableIntStateOf(0) }
    if (live != null && live.size > 1) LaunchedEffect(live, loopMs) {
        while (true) { kotlinx.coroutines.delay((loopMs / live.size).coerceAtLeast(30L)); tick++ }
    }
    val shape = RoundedCornerShape(6.dp)
    val frame = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.primary
    for (lay in nodes) {
        // (the cards with their picture inside)
        if (lay.pic) continue
        val id = lay.n.id
        val sel = id == selected
        val still = thumbs.stills[id]
        if (still == null && !(sel && live != null)) continue
        val edge = if (sel) max(lay.w * 0.75f, 72f) else 52f
        Box(
            Modifier
                .offset {
                    val s = toScreen(Offset(lay.n.x, lay.n.y - edge - (if (lay.topUsed) 14f else 4f)))
                    androidx.compose.ui.unit.IntOffset(s.x.roundToInt(), s.y.roundToInt())
                }
                .size((edge * zoom()).dp)
                .clip(shape)
                .background(Color(0xFF202020))
                .border(if (sel) 1.5.dp else 1.dp, if (sel) accent else frame, shape),
        ) {
            CheckerBackdrop()
            if (sel && live != null) androidx.compose.foundation.Image(live[tick], null, Modifier.fillMaxSize())
            else if (still != null) androidx.compose.foundation.Image(still, null, Modifier.fillMaxSize(), filterQuality = androidx.compose.ui.graphics.FilterQuality.Low)
            // the lowest and highest value it gives over the loop
            thumbs.ranges[id]?.let { t ->
                val fs = with(LocalDensity.current) { (7.5f * zoom()).dp.toSp() }
                Text(t, Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.62f)), color = Color.White, fontSize = fs, lineHeight = fs * 1.25f, maxLines = 1, softWrap = false, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

/** Beside each output of the selected node [lay]: the lowest and highest value it gives over the element and the loop. Taps pass through. */
@Composable
private fun OutRangeLabels(lay: NodeLayout, ranges: androidx.compose.runtime.State<Pair<String, Map<String, String>>?>?, zoom: () -> Float, toScreen: (Offset) -> Offset) {
    // (null: still being sampled)
    val found = ranges?.value?.takeIf { it.first == lay.n.id }?.second
    val density = LocalDensity.current
    val shape = RoundedCornerShape(5.dp)
    // folded, all outputs sit on one spot: their labels below each other, by name
    val together = lay.outs.size > 1 && lay.outs.map { lay.outPos(it.key) }.distinct().size == 1
    lay.outs.forEachIndexed { i, o ->
        if (o.type == ST.MATRIX || (o.type == ST.IMAGE && NodeLib.isItemOut(o.key))) return@forEachIndexed
        val t = if (found == null) "…" else found[o.key] ?: "no value"
        val at = lay.outPos(o.key) ?: return@forEachIndexed
        // (still readable zoomed out)
        val fs = with(density) { (9f * zoom()).coerceIn(8f, 16f).dp.toSp() }
        Text(
            if (together) "${o.label}: $t" else t,
            Modifier.layout { measurable, room ->
                val p = measurable.measure(androidx.compose.ui.unit.Constraints())
                layout(0, 0) {
                    val s = toScreen(at)
                    // (never past the canvas's right edge while its output is in view)
                    val x = s.x + 9f * density.density * zoom()
                    val most = room.maxWidth - p.width - 4f * density.density
                    p.place((if (s.x < room.maxWidth) minOf(x, most).coerceAtLeast(0f) else x).roundToInt(), (s.y - p.height / 2f + if (together) i * p.height * 1.1f else 0f).roundToInt())
                }
            }.border(1.dp, typeColor(o.type), shape).background(Color.Black.copy(alpha = 0.78f), shape).padding(horizontal = 5.dp, vertical = 1.dp),
            color = Color.White, fontSize = fs, lineHeight = fs * 1.25f, maxLines = 1, softWrap = false,
        )
    }
}

/** The circle on the start of the previewed output's wire, its middle at [at] (px); [on]: the preview is on. */
@Composable
private fun PreviewMark(on: Boolean, at: () -> Offset, zoom: () -> Float, onTap: () -> Unit) {
    val density = LocalDensity.current.density
    val r = 9f * zoom()
    Box(
        Modifier.offset { val s = at(); androidx.compose.ui.unit.IntOffset((s.x - r * density).roundToInt(), (s.y - r * density).roundToInt()) }
            .size((2 * r).dp).shadow(3.dp, CircleShape).clip(CircleShape)
            .background(if (on) Color(0xFFB69DF8) else MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
            .clickable(onClick = onTap),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Filled.Visibility, "Remove the preview", Modifier.size((11f * zoom()).dp), tint = if (on) Color(0xFF21005D) else MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** A dark checkerboard behind a picture's transparent parts. */
@Composable
internal fun CheckerBackdrop() {
    Canvas(Modifier.fillMaxSize()) {
        val c = 6f * density
        val light = Color(0xFF3A3A3A)
        var y = 0f; var row = 0
        while (y < size.height) {
            var x = if (row % 2 == 0) 0f else c
            while (x < size.width) { drawRect(light, Offset(x, y), androidx.compose.ui.geometry.Size(c, c)); x += 2 * c }
            y += c; row++
        }
    }
}

/** The preview corner's radius in dp, at rest; a wire counts in it a little wider. */
private const val DROP_ZONE = 60f
/** A wire let go this near is in the zone. */
private const val DROP_ZONE_HOT = 64f
/** The preview's zone against the add corner's, and the middle of it below the canvas's top (dp). */
private const val PREVIEW_ZONE_SCALE = 0.8f
private const val PREVIEW_ZONE_Y = 120f

/** The wire slants to pick from (degrees off upright; 0 = off). */
private val SLOPES = listOf(20f, 30f, 45f, 0f, 10f)

/**
 * The Preview node shown as a circle: its id and where the circle sits (a short way along the
 * wire out of the previewed output, in [v]'s scope); null: nothing previewed here.
 */
private fun previewMark(g: NodeGraph, v: ScopeView): Pair<String, Offset>? {
    val vn = g.nodes.firstOrNull { it.type == NodeLib.VIEWER && it.group == v.scope } ?: return null
    val l = g.linkInto(vn.id, "in") ?: return null
    val lay = v.node(l.from) ?: return null
    return if (l.outBottom) lay.bottomOutPos(l.out)?.let { vn.id to it + Offset(0f, 20f) }
    else lay.outPos(l.out)?.let { vn.id to it + Offset(20f, 0f) }
}
