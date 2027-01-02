package com.subspace.stickerlab.ui.editor

import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Tune
import com.subspace.stickerlab.ui.common.SettingPart
import com.subspace.stickerlab.ui.common.SettingBundles
import com.subspace.stickerlab.ui.common.SettingBundle
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.ui.common.typeAboveKeyboard
import com.subspace.stickerlab.ui.common.CompactToggle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.subspace.stickerlab.ui.common.grabbed
import com.subspace.stickerlab.anim.EffectDrives
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.ui.common.HueRow
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.Folds
import com.subspace.stickerlab.ui.common.Tracks
import kotlin.math.roundToInt

/**
 * The Effects node ([NodeLib.EFFECTS]): drawn like the Effects tab's list (cards with their
 * settings) with the node's image sockets on its side. Its effects are [GNode.mods], edited through
 * [com.subspace.stickerlab.data.NodeGraph.withNodeMods]; their values have the usual property paths
 * ([Props.modParam] with the inner effect's id, found by [com.subspace.stickerlab.data.Element.mod]),
 * so links, animation and the property panel work on them as on any effect.
 */
/** Opens the editor's add-effect menu for an Effects node (provided by the editor screen). */
/** The id of the stack effect being tried from the add-effect menu (marked like the menu's tried effect). */
internal val LocalTriedStackFx = androidx.compose.runtime.compositionLocalOf<String?> { null }
internal val LocalStackFxMenu =androidx.compose.runtime.compositionLocalOf<((StackTarget) -> Unit)?> { null }

internal object NodeStack {
    /** The card's width (wider than other nodes: it holds effect cards). */
    const val W = 340f
    /** The most the list of effects takes (dp); more than that scrolls. */
    const val MAX_H = 440f
    /** Measured height of each stack's list (dp, by node id), for [NodeLayout.h]. */
    private val measured = mutableStateMapOf<String, Float>()

    /** Effect types a stack does not take: no graph inside a graph's stack, no bones. */
    val NOT_IN_STACK = setOf(EffectType.NODE_FX, EffectType.BEND, EffectType.GRAB_PASS, EffectType.MASK)

    fun foldKey(fx: Effect) = "nodefx/${fx.id}"

    /** The height of [n]'s list under its sockets: measured, else estimated. */
    fun listHeight(n: GNode): Float = measured[n.id] ?: estimate(n).coerceAtMost(MAX_H + 8f)

    /**
     * Where the socket of [key] of stack node [n] is under the list's top (dp): level with its row
     * while that is on screen. Else (its effect folded, another category, scrolled away) there is
     * none, unless a wire is in it ([wired]): that ends at its row's or effect's place, within the list.
     */
    fun sockY(n: GNode, key: String, wired: Boolean): Float? {
        val h = listHeight(n)
        val row = rowY(n.id, key)
        if (row != null && row >= 4f && row <= h - 4f) return row
        if (!wired) return null
        val mod = key.split('~').getOrNull(1)
        return (row ?: mod?.let { rowY(n.id, barKey(it)) } ?: 18f).coerceIn(6f, (h - 6f).coerceAtLeast(6f))
    }

    fun measured(id: String, h: Float) { if (measured[id] != h) measured[id] = h }

    /**
     * Where rows of a stack's list are, measured (dp from the list's top to the row's middle, by
     * node id and row key): a driven value's slider (its socket key, `d~…`) and an effect's bar
     * (`bar~<effect id>`). A driven value's socket sits there, on the left edge ([NodeLayout.inPos]).
     */
    private val rows = mutableStateMapOf<String, Float>()

    fun rowY(node: String, key: String): Float? = rows["$node|$key"]
    fun placeRow(node: String, key: String, y: Float) { val k = "$node|$key"; if (rows[k] != y) rows[k] = y }
    fun dropRow(node: String, key: String) { rows.remove("$node|$key") }
    fun barKey(mod: String) = "bar~$mod"

    /** A driven value's factor socket ([EffectDrives.Drive.sock]). */
    fun isDriveSock(key: String) = key.startsWith("d~")

    /**
     * Driven values' sockets sit level with their sliders in the list (their factor slider under
     * the value) while the inputs are on the left edge, the default; on another edge they stay rows
     * of the top section.
     */
    fun socketsInList(n: GNode) = com.subspace.stickerlab.data.NodeSides.inSides(com.subspace.stickerlab.data.NodeSides.of(n))[0] ==
        com.subspace.stickerlab.data.NodeSides.LEFT

    private fun estimate(n: GNode): Float = 8f + 36f + (if (n.mods.isEmpty()) 30f else 0f) + n.mods.sumOf { fx ->
        val open = Folds.isOpen(foldKey(fx), default = false)
        (34f + if (open) 40f * (fx.spec.params.size + fx.spec.colors.count { !it.hidden && com.subspace.stickerlab.data.GroupFx.shows(fx, it) } + 1) else 0f).toDouble()
    }.toFloat()

    /** A new effect of [type] for a stack (opened). */
    fun create(type: EffectType): Effect = Effect.create(type).also { Folds.set(foldKey(it), true) }

    /** [fx] with new ids (its own and any inside it), for duplicates and pasted nodes. */
    fun fresh(fx: Effect): Effect = fx.copy(
        id = com.subspace.stickerlab.data.Ids.new("fx"),
        graph = fx.graph?.let { g -> g.copy(nodes = g.nodes.map { n -> n.copy(mods = n.mods.map(::fresh)) }) },
    )
}

/**
 * Reports where rows of a stack's list are to [NodeStack] ([NodeStack.placeRow]): relative to the
 * list, so the card's zoom does not matter. A row reports when it is placed; the list re-reports
 * all rows when it moves (a row may be placed before the list is).
 */
internal class StackRows(private val node: String, private val density: Float) {
    private var list: androidx.compose.ui.layout.LayoutCoordinates? = null
    private val seen = HashMap<String, androidx.compose.ui.layout.LayoutCoordinates>()

    fun list(c: androidx.compose.ui.layout.LayoutCoordinates) { list = c; for ((k, rc) in seen) place(k, rc) }
    fun row(key: String, c: androidx.compose.ui.layout.LayoutCoordinates) { seen[key] = c; place(key, c) }
    /** How far [c] is from the list's left edge (px in the card's own units), null = not placed yet. */
    fun left(c: androidx.compose.ui.layout.LayoutCoordinates): Float? = list?.takeIf { it.isAttached && c.isAttached }?.localPositionOf(c, Offset.Zero)?.x

    fun gone(key: String) { seen.remove(key); NodeStack.dropRow(node, key) }

    private fun place(key: String, c: androidx.compose.ui.layout.LayoutCoordinates) {
        val l = list ?: return
        if (!l.isAttached || !c.isAttached) return
        NodeStack.placeRow(node, key, (l.localPositionOf(c, Offset.Zero).y + c.size.height / 2f) / density)
    }
}

/** Marks a row of a stack's list for [StackRows]; forgets it when it leaves (an effect folded or deleted). */
@Composable
private fun rowSpot(rows: StackRows, key: String): Modifier {
    androidx.compose.runtime.DisposableEffect(rows, key) { onDispose { rows.gone(key) } }
    return Modifier.onGloballyPositioned { rows.row(key, it) }
}


@Composable
internal fun EffectStackCard(
    lay: NodeLayout, ed: NodeEd, screen: () -> Offset, zoom: () -> Float, selected: Boolean, picked: Boolean, error: String?,
    onSelect: () -> Unit, onMove: (Offset) -> Unit, onMoveEnd: () -> Unit,
    onWireStart: (key: String, input: Boolean) -> Unit, onWireMove: (Offset) -> Unit, onWireEnd: () -> Unit,
    onOutTap: (key: String) -> Unit, actions: () -> List<NodeAction>,
) {
    Folds.Init()
    val n = lay.n
    val def = lay.def
    val density = LocalDensity.current.density
    val pad = 12f
    val move by rememberUpdatedState(onMove)
    val moveEnd by rememberUpdatedState(onMoveEnd)
    val select by rememberUpdatedState(onSelect)
    val cat = def?.cat?.color?.let { Color(it) } ?: Color(0xFF7A4FD0)
    val shape = nodeCorners(8f)
    val mods = n.mods
    // edits the node's effects (the list, applied first to last)
    val edit: (Boolean, (List<Effect>) -> List<Effect>) -> Unit = { live, f ->
        ed.setGraph(live) { g -> g.withNodeMods(n.id, f(g.node(n.id)?.mods ?: emptyList())) }
    }
    var adding by remember { mutableStateOf(false) }
    // the editor's add-effect menu, aimed at this stack (its own small menu where there is none)
    val stackMenu = LocalStackFxMenu.current
    // where the driven values' rows are, for their sockets (left edge, level with the slider)
    val rows = remember(n.id, density) { StackRows(n.id, density) }
    val inList = NodeStack.socketsInList(n)
    // the effects copied from an Effects window (or another stack): pasted on top of this stack
    val clip = com.subspace.stickerlab.data.LabClipboard.get(androidx.compose.ui.platform.LocalContext.current)
    val copied = clip.slots.collectAsState().value[com.subspace.stickerlab.data.ClipKind.EFFECT]?.firstOrNull()
        ?.mods?.filter { it.type !in NodeStack.NOT_IN_STACK }.orEmpty()
    val addEffect = { stackMenu?.invoke(StackTarget(ed.elId, ed.mod().id, n.id)) ?: run { adding = true } }
    val paste = { edit(false) { l -> l + copied.map { NodeStack.fresh(it) } } }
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
            Row(
                Modifier.fillMaxWidth().height(NodeLayout.HEAD.dp).background(headerBrush(cat, n.muted))
                    .headerDrag(n.id, density, {}, { move(it) }, { moveEnd() })
                    .padding(start = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (def != null) Icon(nodeLook(def).icon, null, Modifier.size(15.dp), tint = if (n.muted) Color.White else catLight(def.cat))
                Spacer(Modifier.width(4.dp))
                Text(
                    n.title(def?.label ?: n.type) + if (mods.isEmpty()) "" else " · ${mods.size}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = headShadow),
                    textDecoration = if (n.muted) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f),
                )
                if (ed.graph().view == n.id) Icon(Icons.Filled.Visibility, "Previewed", Modifier.size(15.dp), tint = Color.White)
                if (picked) Icon(Icons.Filled.CheckCircle, "Selected", Modifier.padding(start = 2.dp).size(16.dp), tint = MaterialTheme.colorScheme.primary)
                else {
                    StackBarButtons("effect", if (copied.isEmpty()) null else paste, addEffect)
                    Text(
                        if (n.collapsed) "▸" else "▾", fontSize = 11.sp, color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.clickable { ed.setGraph(false) { g -> g.copy(nodes = g.nodes.map { if (it.id == n.id) it.copy(collapsed = !it.collapsed) else it }) } }.padding(horizontal = 4.dp),
                    )
                    CardMenu(actions, title = "Effects")
                }
            }
            if (!n.collapsed) {
                // the image in (left) and out (right, in its box), as on the other nodes
                val g0 = ed.graph()
                TopSection(lay, ed, ed.mod(), g0.links.filter { it.to == n.id }.map { it.input }.toSet(), cat)
                // the effects, as in the Effects tab: the top one is applied last (on top)
                Column(
                    Modifier.fillMaxWidth().claimsCanvas().onSizeChanged { NodeStack.measured(n.id, it.height / density) }
                        .onGloballyPositioned { rows.list(it) }.stackDropZone(n.id, StackDrag.FX).padding(horizontal = 6.dp, vertical = 4.dp)
                        .heightIn(max = NodeStack.MAX_H.dp).verticalScroll(rememberScrollState()),
                ) {
                    if (mods.isEmpty()) Text(
                        "No effects yet (+ above): the image passes through.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
                    )
                    val count = mods.size
                    for ((shownAt, fx) in mods.asReversed().withIndex()) androidx.compose.runtime.key(fx.id) {
                        StackEffectCard(n, fx, shownAt, count, ed, edit, rows, inList)
                    }
                }
                Spacer(Modifier.height(NodeLayout.FOOT.dp))
            }
        }
        if (!n.collapsed) {
            val g = ed.graph()
            val sockPick = LocalSockPick.current
            for (o in lay.outs) {
                val p = lay.outPos(o.key)?.takeIf { lay.outShown(o.key) } ?: continue
                val shown = g.view.let { gv -> gv != null && g.node(gv)?.type == NodeLib.VIEWER && g.linkInto(gv, "in")?.let { it.from == n.id && it.out == o.key } == true }
                SocketDot(p.x - n.x + pad, p.y - n.y, o.type, shown, n.id to o.key, { onWireStart(o.key, false) }, onWireMove, onWireEnd,
                    onTap = { if (selected || picked) onOutTap(o.key) else select(); sockPick?.pick?.invoke(SockRef(n.id, o.key, false)) })
            }
            for (i in lay.ins) {
                val p = lay.inPos(i.key) ?: continue
                // a tap picks the input (Copy takes it; Paste links to it)
                SocketDot(p.x - n.x + pad, p.y - n.y, i.type, sockPick?.picked == SockRef(n.id, i.key, true), n.id to "in:" + i.key, { onWireStart(i.key, true) }, onWireMove, onWireEnd,
                    onTap = sockPick?.let { sp -> { sp.pick(SockRef(n.id, i.key, true)) } }, dim = lay.ports && sideTaken(g, lay, i.key, false))
            }
            // the extra sockets ([GNode.ports]): inputs on the top edge, outputs on the bottom edge
            if (lay.ports) {
                for (i in lay.ins) {
                    val p = lay.topInPos(i.key) ?: continue
                    SocketDot(p.x - n.x + pad, p.y - n.y, i.type, false, n.id to "top:" + i.key, { onWireStart(ALT + i.key, true) }, onWireMove, onWireEnd, dim = sideTaken(g, lay, i.key, true))
                }
                for (o in lay.outs) {
                    val p = lay.bottomOutPos(o.key) ?: continue
                    SocketDot(p.x - n.x + pad, p.y - n.y, o.type, false, n.id to "bottom:" + o.key, { onWireStart(ALT + o.key, false) }, onWireMove, onWireEnd)
                }
            }
        }
    }
    if (error != null && selected) Text(
        error, fontSize = 10.sp, color = Color(0xFFE5484D), maxLines = 3,
        modifier = Modifier.offset { val s = screen(); IntOffset(s.x.roundToInt(), (s.y + (lay.h + 4f) * density * zoom()).roundToInt()) }.width((lay.w * zoom()).dp),
    )
    if (adding) StackEffectPicker(ed, onDismiss = { adding = false }, onShader = { def ->
        adding = false
        edit(false) { it + NodeStack.create(EffectType.SHADER_FX).copy(shader = def, label = def.name) }
    }) { t ->
        adding = false
        edit(false) { it + NodeStack.create(t) }
    }
}

/** One effect of a stack: its bar (fold, name, on / off, menu) and, open, its settings. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun StackEffectCard(
    n: GNode, fx: Effect, shownAt: Int, count: Int, ed: NodeEd, edit: (Boolean, (List<Effect>) -> List<Effect>) -> Unit,
    /** Where its rows are ([NodeStack.rowY]); [inList]: driven values' sockets and factors sit in this card. */
    rows: StackRows, inList: Boolean,
) {
    val key = NodeStack.foldKey(fx)
    val open = Folds.isOpen(key, default = false)
    val set: (Effect, Boolean) -> Unit = { nm, live -> edit(live) { l -> l.map { if (it.id == fx.id) nm else it } } }
    // the list is applied first to last; shown reversed (the top is on top)
    val at = count - 1 - shownAt
    fun moveTo(to: Int) = edit(false) { l ->
        val i = l.indexOfFirst { it.id == fx.id }
        if (i < 0) l else l.toMutableList().apply { add(to.coerceIn(0, l.size - 1), removeAt(i)) }
    }
    val shape = nodeCorners(10f)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val tried = LocalTriedStackFx.current == fx.id
    Column(
        Modifier.fillMaxWidth().padding(vertical = 2.dp).grabbed(StackDrag.item == fx.id, shape).alpha(if (StackDrag.item == fx.id) 0.7f else 1f).clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (fx.on) 0.55f else 0.25f))
            .border(if (tried) 2.dp else 1.dp, if (tried) PreviewOrange else MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 4.dp),
    ) {
        // folded: its driven values' sockets sit at this bar
        Row(Modifier.fillMaxWidth().height(34.dp).then(rowSpot(rows, NodeStack.barKey(fx.id))).padding(end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            StackDragHandle(StackDrag.FX, n.id, fx.id) { to -> ed.setGraph(false) { g -> g.movedEffect(n.id, fx.id, to) } }
            Icon(
                if (open) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowRight, if (open) "Fold" else "Unfold",
                Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).clickable { Folds.set(key, !open) },
            )
            // the title with the blend mode under it; the square at its end is the button: tap for the menu of
            // them (open / closed; ◀ ▶ in it step through them)
            var blendMenu by remember { mutableStateOf(false) }
            val bs = ModBlend.choices(fx.type)
            com.subspace.stickerlab.ui.common.BlendTitleTab(
                label = fx.blend.label, color = MaterialTheme.colorScheme.primary,
                onClick = { blendMenu = !blendMenu },
                modifier = Modifier.weight(1f).height(34.dp),
                menu = {
                    val pv = if (blendMenu) blendPreviewUi(true, BlendTarget.StackFx(ed.elId, ed.mod().id, n.id, fx.id, bs)) else null
                    com.subspace.stickerlab.ui.common.BlendMenu(
                        blendMenu, { blendMenu = false }, bs.map { it.label }, bs.indexOf(fx.blend), "Blend",
                        previews = pv?.previews, showPreviews = pv?.show == true, onShowPreviews = pv?.setShow,
                    ) { i -> set(fx.copy(blend = bs[i]), false) }
                },
            ) {
                Text(
                    "${count - shownAt}. ${fx.title}", fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (fx.on) null else TextDecoration.LineThrough,
                    modifier = Modifier.fillMaxWidth().clickable { Folds.set(key, !open) },
                )
            }
            var menu by remember { mutableStateOf(false) }
            Box {
                Icon(Icons.Filled.MoreVert, "Effect options", Modifier.size(22.dp).clip(CircleShape).clickable { menu = true }.padding(2.dp))
                if (menu) DropdownMenu(true, { menu = false }) {
                    @Composable
                    fun item(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean = true, tint: Color = Color.Unspecified, run: () -> Unit) =
                        DropdownMenuItem(
                            text = { Text(label, fontSize = 13.sp, color = if (tint == Color.Unspecified) Color.Unspecified else tint) },
                            leadingIcon = { Icon(icon, null, Modifier.size(18.dp), tint = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else tint) },
                            onClick = { menu = false; run() }, enabled = enabled, modifier = Modifier.height(38.dp),
                        )
                    item("Up (applied later)", Icons.Filled.ArrowUpward, at < count - 1) { moveTo(at + 1) }
                    item("Down (applied earlier)", Icons.Filled.ArrowDownward, at > 0) { moveTo(at - 1) }
                    ModBlend.choices(fx.type).takeIf { it.size > 1 }?.let { bs ->
                        Text("Blend", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                        Row(Modifier.padding(horizontal = 8.dp).width(220.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Column(Modifier.fillMaxWidth()) {
                                bs.chunked(3).forEach { rowBs ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                                        rowBs.forEach { b ->
                                            Text(
                                                b.label, fontSize = 11.sp, maxLines = 1,
                                                fontWeight = if (b == fx.blend) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (b == fx.blend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                                    .background(if (b == fx.blend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                                    .clickable { set(fx.copy(blend = b), false) }.padding(horizontal = 6.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item("Copy (paste it in an Effects window or another stack)", Icons.Filled.ContentCopy) {
                        com.subspace.stickerlab.data.LabClipboard.get(ctx).put(
                            com.subspace.stickerlab.data.ClipEntry(com.subspace.stickerlab.data.ClipKind.EFFECT, fx.title, "", "", mods = listOf(fx)),
                        )
                    }
                    item("Duplicate", Icons.Filled.ContentCopy) {
                        edit(false) { l -> l.toMutableList().apply { add(l.indexOfFirst { it.id == fx.id } + 1, NodeStack.fresh(fx)) } }
                    }
                    item("Delete", Icons.Filled.Delete, tint = Color(0xFFE5484D)) {
                        // its driven values (sockets and wires) go with it
                        ed.setGraph(false) { g ->
                            val g2 = g.withNodeMods(n.id, g.node(n.id)?.mods.orEmpty().filter { it.id != fx.id })
                            g2.copy(
                                nodes = g2.nodes.map { if (it.id == n.id) it.copy(drive = it.drive.filter { d -> EffectDrives.parse(d)?.mod != fx.id }) else it },
                                links = g2.links.filter { !(it.to == n.id && it.input.startsWith("d~${fx.id}~")) && !(it.from == n.id && it.out == NodeLib.itemOut(fx.id)) },
                            )
                        }
                    }
                }
            }
            Switch(fx.on, { set(fx.copy(on = it), false) }, Modifier.scale(0.6f).size(width = 40.dp, height = 26.dp))
        }
        if (!open) return@Column
        val spec = fx.spec
        val el = ed.elId
        val tools = LocalStackFxTools.current
        if (spec.description.isNotEmpty() && tools?.vm?.appPrefs?.settings?.collectAsState()?.value?.hideFxDescriptions != true) Hint(spec.description)
        StackSettings(n, fx, set, ed, tools, rows, inList)
        Spacer(Modifier.height(4.dp))
    }
}

/**
 * One setting of a stacked effect. [sock]: the input socket that drives it (null: none); [full]: a
 * row of its own, else it shares a row with the next one that does not.
 */
private class StackCell(val sock: String?, val full: Boolean, val body: @Composable () -> Unit)

/**
 * A stacked effect's settings, in the Effects tab's groups and two to a row as there. Every number
 * and switch has its input socket on the card's left edge: a row's first one level with it, the
 * second one's in the gap under the row, with a wire through the gap to it.
 */
@Composable
private fun StackSettings(n: GNode, fx: Effect, set: (Effect, Boolean) -> Unit, ed: NodeEd, tools: StackFxTools?, rows: StackRows, inList: Boolean) {
    val spec = fx.spec
    val el = ed.elId
    val g = ed.graph()

    // [p] as a cell: [own] is its control; driven, its "to" value sits beside it on a row of its own
    fun cell(p: com.subspace.stickerlab.data.ParamSpec, own: @Composable () -> Unit): StackCell {
        if (!EffectDrives.drivable(p)) return StackCell(null, true, own)
        val d = EffectDrives.Drive(fx.id, p.key)
        val linked = g.linkInto(n.id, d.sock) != null
        // a switch follows its input (on while over half): nothing else to set
        if (p.kind == com.subspace.stickerlab.data.ParamKind.BOOL) return StackCell(d.sock, false) { Box(Modifier.alpha(if (linked) 0.5f else 1f)) { own() } }
        // an older file's driven value keeps its factor slider while the factor is not 0
        val legacy = !linked && d.id in n.drive && (ed.mod().params[NodeGraph.key(n.id, d.sock)] ?: 0f) != 0f
        if (!linked && !legacy) return StackCell(d.sock, false, own)
        return StackCell(d.sock, true) {
            // driven: the original slider shrinks (1/3, grayed) and the "to" slider sits on its right
            val toKey = NodeGraph.key(n.id, d.to)
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).alpha(0.5f)) { own() }
                    Box(Modifier.weight(2f)) {
                        ParamControl(
                            p.copy(label = "${p.label} → to"), ed.mod().params[toKey] ?: EffectDrives.startTo(p, EffectDrives.value(fx, p.key)), { v -> ed.setParam(toKey, v, true) }, ed.commit,
                            Props.modParam(el, ed.mod().id, toKey),
                        )
                    }
                }
                if (legacy && inList) {
                    val sock = NodeLib.of(n)?.ins?.firstOrNull { it.key == d.sock }
                    if (sock != null) InputRow(n, sock, ed, ed.mod(), false, g.exposed, label = "${p.label} · factor")
                }
            }
        }
    }
    fun param(p: com.subspace.stickerlab.data.ParamSpec) = cell(p) {
        Box(Modifier.inputMark(StackInput.key(fx.id, p.key, color = false) in g.exposed, 10f)) {
            ParamControl(p, fx.p(p.key), { v -> set(fx.copy(params = fx.params + (p.key to v)), true) }, ed.commit, Props.modParam(el, fx.id, p.key), effect = fx.type)
        }
    }
    fun switch(p: com.subspace.stickerlab.data.ParamSpec, on: Boolean, change: (Boolean) -> Effect) =
        cell(p) { CompactToggle(p.label, on) { v -> set(change(v), false) } }

    val shown = spec.params.filter { p -> p.visible?.invoke { k -> fx.p(k) } != false }
    val cut = if (com.subspace.stickerlab.data.BorderSets.isBorder(fx.type)) shown.firstOrNull { it.key == "cut" } else null
    val by = shown.filter { it !== cut }.groupBy { fxSection(it.key, it.label) }

    val look = buildList {
        if (spec.text != null || com.subspace.stickerlab.data.Gradients.has(fx.type) || fx.type == EffectType.CURVES) add(StackCell(null, true) { StackFxContent(fx, el, set, ed, tools) })
        by[FxSection.LOOK].orEmpty().forEach { add(param(it)) }
    }
    val mix = buildList {
        cut?.let { add(param(it)) }
        add(cell(EffectDrives.OPACITY) {
            CompactSlider(
                "Opacity", fx.opacity, 0f..1f, 1f, { v -> set(fx.copy(opacity = v), true) }, ed.commit,
                icon = Icons.Filled.Opacity, track = Tracks.Overlay, propPath = Props.modParam(el, fx.id, "@opacity"),
            )
        })
        add(switch(EffectDrives.ON, fx.on) { fx.copy(on = it) })
        add(switch(EffectDrives.CLIP, fx.clip) { fx.copy(clip = it) })
        if (com.subspace.stickerlab.anim.SceneReach.hasElements(fx.type)) add(switch(EffectDrives.REPEAT, fx.repeat) { fx.copy(repeat = it) })
        // the camera takes or leaves the node's whole picture, so this is the Node effect's setting
        val element = ed.doc.element(el)
        add(StackCell(null, false) {
            CompactToggle("Camera static", isCameraStatic(ed.mod(), element)) { v ->
                ed.change(false) { m, graph -> withCameraStatic(m.copy(graph = graph), element, v) }
            }
        })
    }
    val colors = buildList {
        by[FxSection.COLOR].orEmpty().forEach { add(param(it)) }
        spec.colors.filter { !it.hidden && com.subspace.stickerlab.data.GroupFx.shows(fx, it) }.forEach { cs ->
            val sock = EffectDrives.Drive(fx.id, EffectDrives.colorKey(cs.key)).sock
            val linked = g.linkInto(n.id, sock) != null
            add(StackCell(sock, true) {
                val path = Props.modColor(el, fx.id, cs.key)
                // (a wire gives the color: its own is not used)
                Box(Modifier.alpha(if (linked) 0.5f else 1f).inputMark(StackInput.key(fx.id, cs.key, color = true) in g.exposed, 10f)) { HueRow(
                    cs.label, fx.c(cs.key), { v -> set(fx.copy(colors = fx.colors + (cs.key to v)), true) }, ed.commit,
                    onCustom = { ed.onColor("${fx.title}: ${cs.label}", path, PATTERN_COLORS) }, propPath = path,
                ) }
            })
        }
    }
    val motion = buildList {
        by[FxSection.MOTION].orEmpty().forEach { add(param(it)) }
        if (spec.timed) {
            add(StackCell(null, true) { StackTiming(fx, set, ed, tools) })
            add(cell(EffectDrives.OFFSET) { TimeOffsetRow(fx.offset, { v -> set(fx.copy(offset = v), true) }, ed.commit, Props.modParam(el, fx.id, "@offset")) })
        }
    }
    val place = buildList {
        by[FxSection.PLACE].orEmpty().forEach { add(param(it)) }
        if (spec.anchorLabel != null && tools != null) add(StackCell(null, true) { StackAnchor(fx, el, set, ed, tools) })
    }
    fun shared(gradient: Boolean) = sharedRows(fx, gradient, { set(it, true) }, ed.commit, { Props.modParam(el, fx.id, it) }) { cs ->
        val path = Props.modColor(el, fx.id, cs.key)
        HueRow(cs.label, fx.c(cs.key), { v -> set(fx.copy(colors = fx.colors + (cs.key to v)), true) }, ed.commit, onCustom = { ed.onColor("${fx.title}: ${cs.label}", path, PATTERN_COLORS) }, propPath = path)
    }.map { StackCell(null, it.wide, it.body) }
    // behind the category buttons of the Effects tab, its boxes in them
    fun part(key: String, title: String, cells: List<StackCell>) =
        if (cells.isEmpty()) null else SettingPart("fxbox/${fx.type.name}/$key", title) { StackGrid(key, cells, rows, inList) }
    SettingBundles(
        "nodetab/${fx.type.name}",
        listOf(
            SettingBundle("Look", Icons.Filled.Tune, listOfNotNull(part("look", "Look", look), part("link", "Other element", listOfNotNull(com.subspace.stickerlab.data.ExtraSpecs.link(fx)?.let { label -> StackCell(null, true) { LinkedElementRow(label, fx, el, ed.doc) { set(it, false) } } })))),
            SettingBundle("Mix · Color", Icons.Filled.Palette, listOfNotNull(part("mix", "Mixing", mix), part("colors", "Colors", colors), part("owngradient", "Gradient colors", shared(true)))),
            SettingBundle("Motion · Place", Icons.Filled.OpenWith, listOfNotNull(part("motion", "Motion", motion), part("place", "Placement", place), part("where", "Where and when", shared(false)))),
            SettingBundle("Variation", Icons.Filled.Style, listOfNotNull(part("variation", "Variation", by[FxSection.VARIATION].orEmpty().map { param(it) }))),
        ),
        // the left edge is the sockets': nothing between them and their settings
        buttonsRight = true,
        foldable = true,
    )
}

/** The Effects node's setting (its socket) a held wire would go to: marked in the list. */
internal val LocalWireOver = androidx.compose.runtime.compositionLocalOf<String?> { null }

private fun Modifier.wireMark(on: Boolean) = if (!on) this else drawWithContent {
    drawContent()
    val r = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx())
    drawRoundRect(WIRE_OVER.copy(alpha = 0.22f), cornerRadius = r)
    drawRoundRect(WIRE_OVER, cornerRadius = r, style = androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx()))
}

/** [cells] two to a row (where sliders are packed), each with its wire to its socket. */
@Composable
private fun StackGrid(group: String, cells: List<StackCell>, rows: StackRows, inList: Boolean) {
    val pack = com.subspace.stickerlab.ui.common.LocalPackSliders.current
    Column(Modifier.fillMaxWidth()) {
        var i = 0
        val over = LocalWireOver.current
        while (i < cells.size) {
            val a = cells[i]
            val b = cells.getOrNull(i + 1)?.takeIf { pack && !a.full && !it.full }
            val at = i
            i += if (b == null) 1 else 2
            androidx.compose.runtime.key(a.sock ?: "$group$at") {
                val spot = if (inList && a.sock != null) rowSpot(rows, a.sock).then(wire(rows, false)) else Modifier
                Row(Modifier.fillMaxWidth().then(spot), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.weight(1f).wireMark(over != null && a.sock == over)) { a.body() }
                    if (b != null) Box(Modifier.weight(1f).wireMark(over != null && b.sock == over)) { b.body() } else if (pack && !a.full) Spacer(Modifier.weight(1f))
                }
            }
            val second = b?.sock
            // the second one's socket: in the gap under the row
            if (inList && second != null) androidx.compose.runtime.key(second) {
                Box(Modifier.fillMaxWidth().height(10.dp).then(rowSpot(rows, second)).then(wire(rows, true)))
            }
        }
    }
}

/**
 * The wire from the card's left edge (its socket) to a setting: to the row it is level with, or
 * ([up]) along the gap under a row and up into its second setting.
 */
@Composable
private fun wire(rows: StackRows, up: Boolean): Modifier {
    val color = MaterialTheme.colorScheme.outline
    var coords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null, androidx.compose.runtime.neverEqualPolicy()) }
    return Modifier.onGloballyPositioned { coords = it }.drawBehind {
        val from = -(coords?.let(rows::left) ?: return@drawBehind)
        val y = size.height / 2
        val x = if (up) size.width / 2 + 14.dp.toPx() else 0f
        val w = 1.dp.toPx()
        drawLine(color, androidx.compose.ui.geometry.Offset(from, y), androidx.compose.ui.geometry.Offset(x, y), w)
        if (up) drawLine(color, androidx.compose.ui.geometry.Offset(x, y), androidx.compose.ui.geometry.Offset(x, 0f), w)
    }
}

/** What a stacked effect's settings need of the editor: its anchors, speed curves and the frame shown. */
internal class StackFxTools(val vm: EditorViewModel, val time: () -> Float)

internal val LocalStackFxTools = androidx.compose.runtime.compositionLocalOf<StackFxTools?> { null }

/** A stacked effect's text, gradient stops or curves (the parts of its Effects tab card that are no numbers). */
@Composable
private fun StackFxContent(fx: Effect, el: String, set: (Effect, Boolean) -> Unit, ed: NodeEd, tools: StackFxTools?) {
    if (fx.spec.text != null) {
        OutlinedTextField(
            fx.text, { set(fx.copy(text = it), true) }, label = { Text("Text (new line = ↵)") },
            textStyle = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth().typeAboveKeyboard("Text of the effect", fx.text, { set(fx.copy(text = it), true) }, singleLine = false, onDone = ed.commit),
        )
    }
    if (com.subspace.stickerlab.data.Gradients.has(fx.type)) {
        if (tools != null) GradientVariableRow(fx, el, tools.vm)
        GradientEditor(fx, el, set, ed.commit, ed.onColor)
    }
    if (fx.type == EffectType.CURVES) CurvesEditor(fx, set, ed.commit)
    if (fx.type == EffectType.BACKGROUND && tools != null) CutShapeRow(fx, { set(it, true) }, ed.commit)
}

/** A stack node's title bar actions: paste (null: nothing to paste) and a green + to add one [what]. */
@Composable
internal fun StackBarButtons(what: String, onPaste: (() -> Unit)?, onAdd: () -> Unit) {
    // (always there: faint until something is copied)
    Icon(
        Icons.Filled.ContentPaste, "Paste $what",
        Modifier.padding(end = 2.dp).size(24.dp).clip(CircleShape).clickable(enabled = onPaste != null) { onPaste?.invoke() }.padding(4.dp),
        tint = Color.White.copy(alpha = if (onPaste != null) 1f else 0.35f),
    )
    Icon(Icons.Filled.Add, "Add $what", Modifier.padding(end = 2.dp).size(24.dp).clip(CircleShape).clickable(onClick = onAdd).padding(2.dp), tint = ACT_LINK)
}

/** A stacked effect's own point, as on the Effects tab. */
@Composable
private fun StackAnchor(fx: Effect, el: String, set: (Effect, Boolean) -> Unit, ed: NodeEd, tools: StackFxTools) {
    val spec = fx.spec
    val path = Props.modAnchor(el, fx.id)
    AnchorRow(
        spec.anchorLabel!!.take(8), fx.anchor, if (ed.doc.element(el)?.pivot?.on == true) "element anchor" else "element center", ed.doc.anchors, path,
        onChange = { r -> set(fx.copy(anchor = r), false) },
        onPlace = { tools.vm.startPlacing(Placing(Placing.Kind.EFFECT_ANCHOR, path, "${fx.title}: ${spec.anchorLabel}")) },
        onNewAnchor = {
            val id = tools.vm.addAnchor("${fx.title} ${spec.anchorLabel}", scene = false)
            tools.vm.edit { d -> Props.setAnchorRef(d, path, fx.anchor.copy(mode = AnchorMode.NAMED, anchorId = id)) }
        },
    )
}

/** A stacked effect's speed curve, opened in a dialog (the editor's curve panel would sit behind the node editor). */
@Composable
private fun StackTiming(fx: Effect, set: (Effect, Boolean) -> Unit, ed: NodeEd, tools: StackFxTools?) {
    var curve by remember(fx.id) { mutableStateOf(false) }
    TimingRow(fx.timing) { curve = tools != null }
    if (curve && tools != null) Dialog({ curve = false }) {
        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth().heightIn(max = 620.dp)) {
            Column(Modifier.padding(12.dp).verticalScroll(rememberScrollState())) {
                Text("Speed curve: ${fx.title}", fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                CurveEditor(
                    fx.timing, kotlin.math.abs(fx.i("speed")).coerceAtLeast(1), tools.time(),
                    onChange = { c, live -> set(fx.copy(timing = c), live) },
                    onApplyAll = null,
                    keys = ed.doc.markers,
                    onAddMarker = { tools.vm.addMarker() }, onMarker = { id, on -> tools.vm.updateMarker(id) { it.copy(on = on) } },
                )
                TextButton({ curve = false }, Modifier.align(Alignment.End)) { Text("Close") }
            }
        }
    }
}

/** The effect menu (tabs, search, tiles) to add an effect to a stack. */
@Composable
private fun StackEffectPicker(ed: NodeEd, onDismiss: () -> Unit, onShader: (com.subspace.stickerlab.data.ShaderDef) -> Unit, onPick: (EffectType) -> Unit) {
    var importing by remember { mutableStateOf(false) }
    if (importing) { ShaderImportDialog(onAdd = onShader, onDismiss = { importing = false }); return }
    val kind = ed.doc.element(ed.elId)?.kind
    var tab by remember { mutableStateOf(defaultFxTab(kind)) }
    var query by remember { mutableStateOf("") }
    var refused by remember { mutableStateOf(false) }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp, modifier = Modifier.padding(16.dp).fillMaxWidth().heightIn(max = 620.dp)) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Add to the stack", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton({ importing = true }) { Text("Import shader…", fontSize = 12.sp) }
                    FxTabIcons(kind, tab) { tab = it; query = "" }
                }
                MenuSearchField(query, { query = it }, "Search effects", Modifier.fillMaxWidth().padding(vertical = 6.dp))
                if (refused) Text(
                    "Node effects, Grab write effects and Bones can't go in an Effects node.", fontSize = 11.sp, color = Color(0xFFE5484D), modifier = Modifier.padding(bottom = 4.dp),
                )
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    AddEffectGrid(kind = kind, tab = shownFxTab(tab, kind), query = query) { t ->
                        if (t in NodeStack.NOT_IN_STACK) refused = true else onPick(t)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onDismiss) { Text("Close") } }
            }
        }
    }
}
