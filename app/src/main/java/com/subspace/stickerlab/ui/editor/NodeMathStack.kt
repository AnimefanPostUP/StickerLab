package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.VerticalAlignCenter
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.ui.common.grabbed
import com.subspace.stickerlab.anim.MathStack
import com.subspace.stickerlab.anim.ST
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.anim.NodePlans
import androidx.compose.ui.layout.onGloballyPositioned
import com.subspace.stickerlab.data.VisualMod


/** What a vector input has in [GNode.ints] besides whole numbers. */
private val VEC_SETS = listOf(NodeGraph.SINGLE, NodeGraph.VEC3, NodeGraph.VEC4)

/** Edits to a Math node's operations ([GNode.steps]), with their values and wires. */
internal object MathStackEdit {
    /** [g] with [id]'s operations [steps] (a lone first one stored as none). */
    fun withSteps(g: NodeGraph, id: String, steps: List<String>): NodeGraph =
        g.copy(nodes = g.nodes.map { if (it.id == id) it.copy(steps = if (steps == listOf("")) emptyList() else steps) else it })

    /** [m] with operation [op] added after [after] (null: at the end) of node [n]. */
    fun add(m: VisualMod, g: NodeGraph, n: GNode, op: Int, after: String? = null): VisualMod {
        val id = MathStack.newId(n)
        val st = MathStack.steps(n).toMutableList()
        val at = after?.let { st.indexOf(it) + 1 }?.takeIf { it > 0 } ?: st.size
        st.add(at, id)
        // a vector stack's new operation: its vector inputs set as one number (in the bar, no x / y row)
        val g1 = if (n.type != MathStack.VTYPE) g else g.copy(nodes = g.nodes.map { nn ->
            if (nn.id != n.id) nn else nn.copy(ints = nn.ints + listOf("b", "c").map { NodeGraph.SINGLE + it + MathStack.sfx(id) to true })
        })
        return m.copy(graph = withSteps(g1, n.id, st), params = m.params + (NodeGraph.key(n.id, "op~$id") to op.toFloat()))
    }

    /** [m] with operation [step] of [n] copied right after it (its settings and own values; not its wires). */
    fun duplicate(m: VisualMod, g: NodeGraph, n: GNode, step: String): VisualMod {
        val id = MathStack.newId(n)
        val st = MathStack.steps(n).toMutableList().apply { add(indexOf(step) + 1, id) }
        val from = MathStack.sfx(step); val to = MathStack.sfx(id)
        val params = m.params.toMutableMap()
        // its settings and values (a vector's parts too: key.x …)
        for ((k, v) in m.params) ownKey(n, k, step)?.let { (base, part) -> params[NodeGraph.key(n.id, base + to + part)] = v }
        val ints = n.ints.toMutableMap()
        for (k in MathStack.extraKeys(n.type)) for (p in VEC_SETS + "") n.ints[p + k + from]?.let { ints[p + k + to] = it }
        val g2 = withSteps(g, n.id, st).let { gg -> gg.copy(nodes = gg.nodes.map { if (it.id == n.id) it.copy(ints = ints) else it }) }
        return m.copy(graph = g2, params = params)
    }

    /** [m] without operation [step] of [n] (its values and the wires into it go too). */
    fun delete(m: VisualMod, g: NodeGraph, n: GNode, step: String): VisualMod {
        val st = MathStack.steps(n) - step
        if (st.isEmpty()) return m
        val x = MathStack.sfx(step)
        val ins = MathStack.extraKeys(n.type).map { it + x }.toSet()
        val g2 = withSteps(g, n.id, st).let { gg ->
            val out = NodeLib.itemOut(step); val last = st.singleOrNull()?.takeIf { it.isEmpty() }
            gg.copy(links = gg.links.filterNot { (it.to == n.id && it.input in ins) || (it.from == n.id && it.out == out) }
                // one operation left has no output of its own: the node's is the same
                .map { if (last != null && it.from == n.id && it.out == NodeLib.itemOut("")) it.copy(out = NodeLib.def(n.type)!!.outs[0].key) else it }, exposed = gg.exposed.filterNot { ownKey(n, it, step) != null })
        }
        return m.copy(graph = g2, params = m.params.filterKeys { ownKey(n, it, step) == null })
    }

    /** Value key [k] (node.key[~step][.x]) as operation [step]'s own: its key without ending and its part (".x" or ""); else null. */
    fun ownKey(n: GNode, k: String, step: String): Pair<String, String>? {
        val pre = "${n.id}."
        if (!k.startsWith(pre)) return null
        val rest = k.removePrefix(pre)
        val x = MathStack.sfx(step)
        for (base in MathStack.stepKeys(n.type)) {
            if (rest == base + x) return base to ""
            if (rest.startsWith("$base$x.") && rest.substringAfter("$base$x.") in VEC_PARTS) return base to "." + rest.substringAfter("$base$x.")
        }
        return null
    }

    /** Operation [op] of a [from] stack as one of a [to] stack (by its name; Scale ↔ Multiply, modulo ↔ modulo); null = none matches. */
    fun convertOp(from: String, to: String, op: Int): Int? {
        if (from == to) return op
        val names = if (from == MathStack.VTYPE) com.subspace.stickerlab.anim.NodeLib2.VMATH else com.subspace.stickerlab.anim.NodeLib2.MATH
        val into = if (to == MathStack.VTYPE) com.subspace.stickerlab.anim.NodeLib2.VMATH else com.subspace.stickerlab.anim.NodeLib2.MATH
        val name = names.getOrNull(op) ?: return null
        val alias = when (name) {
            "Scale" -> "Multiply"
            "Floored modulo", "Truncated modulo" -> "Modulo"
            "Modulo" -> "Floored modulo"
            else -> name
        }
        return into.indexOf(name).takeIf { it >= 0 } ?: into.indexOf(alias).takeIf { it >= 0 }
    }

    /**
     * [m] with operation [step] of node [fromId] moved into stack node [toId] at place [at] (its
     * settings, values and wires go along; Math ↔ Vector: the operation converted, a number as a
     * vector of one number and a vector as its x). Null = it cannot (no matching operation, or the
     * last one of its node).
     */
    fun moveAcross(m: VisualMod, g: NodeGraph, fromId: String, step: String, toId: String, at: Int): VisualMod? {
        val a = g.node(fromId) ?: return null
        val b = g.node(toId) ?: return null
        if (a.id == b.id || a.type !in MathStack.TYPES || b.type !in MathStack.TYPES) return null
        if (MathStack.steps(a).size < 2) return null
        val x = MathStack.sfx(step)
        val op = NodePlans.prop(m, a.id, "op$x")
        val newOp = convertOp(a.type, b.type, op) ?: return null
        val id = MathStack.newId(b)
        val to = MathStack.sfx(id)
        val toKeys = MathStack.stepKeys(b.type).toSet()
        val toVec = b.type == MathStack.VTYPE
        val params = m.params.toMutableMap()
        val ints = b.ints.toMutableMap()
        for ((k, v) in m.params) {
            val (base, part) = ownKey(a, k, step) ?: continue
            if (base !in toKeys || base == "op") continue
            when {
                part.isEmpty() && toVec && base in setOf("b", "c") -> { params[NodeGraph.key(b.id, "$base$to.x")] = v; ints[NodeGraph.SINGLE + base + to] = true }
                part.isNotEmpty() && !toVec -> if (part == ".x") params[NodeGraph.key(b.id, base + to)] = v
                else -> params[NodeGraph.key(b.id, base + to + part)] = v
            }
        }
        params[NodeGraph.key(b.id, "op$to")] = newOp.toFloat()
        for (k in MathStack.extraKeys(a.type)) {
            if (k !in toKeys) continue
            a.ints[k + x]?.let { ints[k + to] = it }
            if (a.type == b.type) for (p in VEC_SETS) a.ints[p + k + x]?.let { ints[p + k + to] = it }
        }
        // a vector stack's operation without own values: one number, as a new one
        if (toVec && a.type != MathStack.VTYPE) for (k in listOf("b", "c")) ints[NodeGraph.SINGLE + k + to] = true
        val links = g.links.filter { it.to == a.id && MathStack.split(it.input).first == step && MathStack.split(it.input).second in toKeys }
            .map { it.copy(to = b.id, input = MathStack.split(it.input).second + to, lane = null) }
        val st = MathStack.steps(b).toMutableList().apply { add(at.coerceIn(0, size), id) }
        val g1 = withSteps(g, b.id, st).let { gg -> gg.copy(nodes = gg.nodes.map { if (it.id == b.id) it.copy(ints = ints) else it }) }
        // the old place: gone with its values and wires; the wires come back on the new place
        val g2 = g1.copy(links = g1.links.map { if (it.from == a.id && it.out == NodeLib.itemOut(step)) it.copy(from = b.id, out = NodeLib.itemOut(id)) else it })
        val gone = delete(m.copy(graph = g2, params = params), g2, g2.node(a.id)!!, step)
        val gg = gone.graph ?: return null
        return gone.copy(graph = gg.copy(links = gg.links + links))
    }

    /** [n]'s operations with [step] moved by [by] places. */
    fun move(g: NodeGraph, n: GNode, step: String, by: Int): NodeGraph {
        val st = MathStack.steps(n).toMutableList()
        val i = st.indexOf(step); val j = (i + by).coerceIn(0, st.size - 1)
        if (i < 0 || i == j) return g
        st.add(j, st.removeAt(i))
        return withSteps(g, n.id, st)
    }
}

/**
 * The Math node's operations ([NodeLayout.mrows]): each a bar with its symbol (tap: the operations),
 * its first extra input while nothing is linked there and its menu (move, clamp, off, duplicate,
 * delete, as an effect's); its other inputs under it; "Add operation" at the end.
 */
@Composable
internal fun MathSteps(lay: NodeLayout, ed: NodeEd, m: VisualMod, linked: Set<String>) {
    val n = lay.n
    val steps = MathStack.steps(n)
    val exposed = ed.graph().exposed
    val opProp = NodeLib.def(n.type)?.prop("op") ?: return
    val glyphs = opGlyphs(n.type, "op") ?: return
    // reordering: the dragged operation (its bar and input rows) follows the finger, the ones it passes move aside
    val density = LocalDensity.current.density
    var dragStep by remember { mutableStateOf<String?>(null) }
    var dragPx by remember { mutableStateOf(0f) }
    var dragX by remember { mutableStateOf(0f) }
    /** Where the finger is (root px), for a drop on another stack card. */
    var dragRoot by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
    val across = LocalStepDrop.current
    val blocks = steps.map { s -> lay.mrows.filter { it.step == s }.sumOf { it.h.toDouble() }.toFloat() }
    val from = steps.indexOf(dragStep)
    val to = if (from < 0) -1 else run {
        val dy = dragPx / density
        var t = from; var acc = 0f
        if (dy > 0) while (t + 1 < steps.size && dy > acc + blocks[t + 1] / 2) { acc += blocks[t + 1]; t++ }
        else while (t > 0 && -dy > acc + blocks[t - 1] / 2) { acc += blocks[t - 1]; t-- }
        t
    }
    fun shifted(step: String): Modifier {
        if (from < 0) return Modifier
        val j = steps.indexOf(step)
        val dp = when {
            j == from -> return Modifier.zIndex(1f).graphicsLayer { translationY = dragPx; translationX = dragX }
            j in (from + 1)..to -> -blocks[from]
            j in to until from -> blocks[from]
            else -> 0f
        }
        return Modifier.graphicsLayer { translationY = dp * density }
    }
    val drop by rememberUpdatedState {
        // (a second finger came: a pan / zoom, nothing moves)
        val by = if (CanvasFingers.most > 1) { dragStep = null; 0 } else to - from
        // let go over another Math / Vector card: moved there (converted between the two); else reordered here
        val moved = dragStep?.let { st -> dragRoot?.let { r -> across?.invoke(n.id, st, r) } } == true
        if (!moved) dragStep?.let { st -> if (by != 0) ed.setGraph(false) { g -> g.node(n.id)?.let { MathStackEdit.move(g, it, st, by) } ?: g } }
        dragStep = null; dragPx = 0f; dragX = 0f; dragRoot = null
    }
    Column(Modifier.fillMaxWidth().padding(top = NodeLayout.M_PAD.dp)) {
        for (row in lay.mrows) key(row.step, row.key) {
            val k = row.key
            if (k == null) StepBar(n, row, steps, lay, ed, m, opProp, glyphs, shifted(row.step).grabbed(dragStep == row.step, nodeCorners(6f), start = 6.dp, end = 6.dp, vertical = 2.dp), { dragStep = row.step; dragPx = 0f; dragX = 0f }, { d, root -> dragPx += d.y; dragX += d.x; dragRoot = root }, { drop() })
            else lay.ins.firstOrNull { it.key == k }?.let { s ->
                val off = ed.prop(n.id, "off" + MathStack.sfx(row.step)) == 1
                Box(shifted(row.step).alpha(if (off) 0.45f else 1f)) {
                    InputRow(n, s, ed, m, k in linked, exposed, label = stepLabel(k, s.label), height = row.h)
                }
            }
        }
        var adding by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxWidth().height(NodeLayout.ADD_H.dp).padding(horizontal = 6.dp, vertical = 3.dp)) {
            Row(
                Modifier.fillMaxSize().clip(nodeCorners(6f)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, nodeCorners(6f))
                    .clickable { adding = true },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.Add, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(4.dp))
                Text("Add operation", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            }
            OpMenu(adding, { adding = false }, opProp, -1, glyphs) { op ->
                adding = false
                ed.change(false) { mm, g -> g.node(n.id)?.let { MathStackEdit.add(mm.copy(graph = g), g, it, op) } ?: mm.copy(graph = g) }
            }
        }
    }
}

/** An operation's input's name: B / C, else its own (Scale, Angle °). */
private fun stepLabel(key: String, label: String) = MathStack.split(key).second.let { if (it == "b" || it == "c") it.uppercase() else label }

/** One operation's bar. */
@Composable
private fun StepBar(
    n: GNode, row: MathRow, steps: List<String>, lay: NodeLayout, ed: NodeEd, m: VisualMod,
    opProp: com.subspace.stickerlab.anim.Prop, glyphs: Pair<List<String>, List<Pair<String, IntRange>>>,
    shift: Modifier, onDragStart: () -> Unit, onDrag: (androidx.compose.ui.geometry.Offset, androidx.compose.ui.geometry.Offset?) -> Unit, onDragEnd: () -> Unit,
) {
    val st = row.step
    val x = MathStack.sfx(st)
    val i = steps.indexOf(st)
    val op = ed.prop(n.id, "op$x")
    val clamp = ed.prop(n.id, "clamp$x") == 1
    val off = ed.prop(n.id, "off$x") == 1
    val shape = nodeCorners(6f)
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val start by rememberUpdatedState(onDragStart); val move by rememberUpdatedState(onDrag); val end by rememberUpdatedState(onDragEnd)
    Row(
        shift.fillMaxWidth().height(row.h.dp).padding(horizontal = 6.dp, vertical = 2.dp).clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (off) 0.2f else 0.5f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape)
            .padding(start = 3.dp, end = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f).alpha(if (off) 0.45f else 1f), verticalAlignment = Alignment.CenterVertically) {
            // the handle: drag it to move the operation
            // (also with one operation: it can go to another Math / Vector card)
            var handle by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
            Row(
                // (its finger: the canvas would pan with it and end the drag; the number is part of it, so there is more to hold)
                Modifier.fillMaxHeight().widthIn(min = 20.dp).onGloballyPositioned { handle = it }.claimsCanvas().pointerInput(st) {
                    detectDragGestures(onDragStart = { start() }, onDragEnd = { end() }, onDragCancel = { end() }) { ch, d ->
                        ch.consume()
                        move(d, handle?.takeIf { it.isAttached }?.localToRoot(ch.position))
                    }
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.DragIndicator, "Drag to reorder, or onto another Math / Vector node to move it there", tint = dim, modifier = Modifier.size(width = 13.dp, height = 20.dp))
                if (steps.size > 1) Text("${i + 1}", fontSize = 9.sp, color = dim, modifier = Modifier.width(10.dp))
            }
            val inline = row.inline?.let { k -> lay.ins.firstOrNull { it.key == k } }
            OpPicker(opProp, op, glyphs, if (inline != null) Modifier.width(52.dp) else Modifier.weight(1f), compact = inline != null) { v ->
                ed.setParam(NodeGraph.key(n.id, "op$x"), v.toFloat(), false)
            }
            if (inline != null) {
                Spacer(Modifier.width(4.dp))
                val key = NodeGraph.key(n.id, inline.key)
                val label = stepLabel(inline.key, inline.label)
                when {
                    // linked: its socket is level with the bar, the value comes in
                    lay.wired.contains(inline.key) -> Text("$label ←", fontSize = 11.sp, maxLines = 1, color = dim, modifier = Modifier.weight(1f))
                    // a vector set as one number: x = y = z
                    inline.type == ST.VECTOR -> NumField(
                        intLabel(label, isInt(n, inline)), m.params["$key.x"] ?: inline.def[0], inline.def[0], stepOf(n, inline), -1e4f, 1e4f, "$key.x", ed, m,
                        Modifier.weight(1f),
                    )
                    else -> NumField(
                        intLabel(label, isInt(n, inline)), m.params[key] ?: inline.def[0], inline.def[0], stepOf(n, inline), inline.min, inline.max, key, ed, m,
                        Modifier.weight(1f),
                    )
                }
            }
            if (clamp) Text(
                "0‥1", fontSize = 8.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1,
                modifier = Modifier.padding(start = 3.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                    .clickable { ed.setParam(NodeGraph.key(n.id, "clamp$x"), 0f, false) }.padding(horizontal = 3.dp, vertical = 1.dp),
            )
        }
        StepMenu(n, st, i, steps.size, clamp, off, ed)
    }
}

/** An operation's "⋮": as an effect's menu in the Effects tab. */
@Composable
private fun StepMenu(n: GNode, st: String, i: Int, count: Int, clamp: Boolean, off: Boolean, ed: NodeEd) {
    var menu by remember { mutableStateOf(false) }
    val x = MathStack.sfx(st)
    Box {
        Icon(Icons.Filled.MoreVert, "Operation options", Modifier.size(22.dp).clip(CircleShape).clickable { menu = true }.padding(3.dp))
        if (menu) DropdownMenu(true, { menu = false }) {
            @Composable
            fun item(label: String, icon: ImageVector, enabled: Boolean = true, tint: Color = Color.Unspecified, run: () -> Unit) = DropdownMenuItem(
                text = { Text(label, fontSize = 13.sp, color = tint) },
                leadingIcon = { Icon(icon, null, Modifier.size(18.dp), tint = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else tint) },
                onClick = { menu = false; run() }, enabled = enabled, modifier = Modifier.height(38.dp),
            )
            fun edit(f: (VisualMod, NodeGraph, GNode) -> VisualMod) = ed.change(false) { mm, g -> g.node(n.id)?.let { f(mm.copy(graph = g), g, it) } ?: mm.copy(graph = g) }
            item("Up (done earlier)", Icons.Filled.ArrowUpward, i > 0) { ed.setGraph(false) { g -> g.node(n.id)?.let { MathStackEdit.move(g, it, st, -1) } ?: g } }
            item("Down (done later)", Icons.Filled.ArrowDownward, i < count - 1) { ed.setGraph(false) { g -> g.node(n.id)?.let { MathStackEdit.move(g, it, st, 1) } ?: g } }
            if (n.type == MathStack.TYPE) DropdownMenuItem(
                text = { Text((if (clamp) "☑ " else "☐ ") + "Clamp to 0 – 1", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Filled.VerticalAlignCenter, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                onClick = { menu = false; ed.setParam(NodeGraph.key(n.id, "clamp$x"), if (clamp) 0f else 1f, false) }, modifier = Modifier.height(38.dp),
            )
            if (count > 1) item(if (off) "Turn on" else "Turn off (skipped)", Icons.Filled.PowerSettingsNew) {
                ed.setParam(NodeGraph.key(n.id, "off$x"), if (off) 0f else 1f, false)
            }
            item("Duplicate", Icons.Filled.ContentCopy) { edit { mm, g, nn -> MathStackEdit.duplicate(mm, g, nn, st) } }
            item("Delete", Icons.Filled.Delete, count > 1, tint = if (count > 1) Color(0xFFE5484D) else Color.Unspecified) { edit { mm, g, nn -> MathStackEdit.delete(mm, g, nn, st) } }
            if (count > 1) Text(
                "Done first to last: each takes the value from above.", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Normal, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).width(200.dp),
            )
        }
    }
}

/**
 * The node editor's drop of a Math / Vector operation let go away from its card: (node, operation,
 * finger in root px) → true when it was moved into the stack card there.
 */
internal val LocalStepDrop = androidx.compose.runtime.compositionLocalOf<((String, String, androidx.compose.ui.geometry.Offset) -> Boolean)?> { null }
