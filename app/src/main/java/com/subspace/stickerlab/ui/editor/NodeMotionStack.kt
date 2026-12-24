package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.subspace.stickerlab.ui.common.grabbed
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.MoreMotionSpecs
import com.subspace.stickerlab.data.MotionBlend
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.MotionSpecs
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.Folds
import kotlin.math.roundToInt

/**
 * The Motion stack node ([com.subspace.stickerlab.anim.MotionNodes.STACK]): its motions
 * ([GNode.motion]) listed as in the Motion tab: applied top to bottom, each Additive or Overwrite,
 * on / off, with its settings. Motions that need a target, paths and bones are left out.
 */
internal object NodeMotion {
    const val W = 240f
    private val measured = mutableStateMapOf<String, Float>()

    /** Motions a stack does not take: those reacting to a target (anchors), paths, bones. */
    val NOT_IN_STACK: Set<String> = MoreMotionSpecs.TARGETED + setOf("path", "recorded", "bones", "own")

    fun foldKey(n: GNode, name: String) = "nodemo/${n.id}/$name"

    fun listHeight(n: GNode): Float = measured[n.id] ?: estimate(n)
    fun measured(id: String, h: Float) { if (measured[id] != h) measured[id] = h }

    private fun estimate(n: GNode): Float {
        val comps = n.motion?.components().orEmpty()
        return 8f + 36f + (if (comps.isEmpty()) 30f else 0f) + comps.sumOf { name ->
            val open = Folds.isOpen(foldKey(n, name), default = false)
            (34f + if (open) 40f * (params(name).size + 1) else 0f).toDouble()
        }.toFloat()
    }

    fun params(name: String) = MotionSpecs.spec(name)?.let { listOf(it.main) + it.subs + MoreMotionSpecs.ADDED[name].orEmpty() }.orEmpty()

    fun label(name: String) = MotionSpecs.spec(name)?.label ?: name

    fun get(fx: Fx, which: String, def: Float) = when (which) {
        "amount" -> fx.amount; "speed" -> fx.speed.toFloat(); "extra" -> fx.extra; else -> fx.v(which, def)
    }
    fun set(fx: Fx, which: String, v: Float) = when (which) {
        "amount" -> fx.copy(amount = v); "speed" -> fx.copy(speed = v.roundToInt()); "extra" -> fx.copy(extra = v); else -> fx.withP(which, v)
    }
}

/** What a Motion stack's title bar and the buttons under its list do. */
internal class MotionStackActions(val copied: List<Pair<String, Fx>>, val paste: (() -> Unit)?, val add: () -> Unit)

/** The actions of the Motion stack [lay]; also shows its own add dialog where the editor has no add menu. */
@Composable
internal fun motionStackActions(lay: NodeLayout, ed: NodeEd): MotionStackActions {
    val stackMenu = LocalStackMotionMenu.current
    val n = lay.n
    val comps = (n.motion ?: MotionSettings()).components()
    val edit: (Boolean, (MotionSettings) -> MotionSettings) -> Unit = { live, f ->
        ed.setGraph(live) { g -> g.copy(nodes = g.nodes.map { if (it.id == n.id) it.copy(motion = f(it.motion ?: MotionSettings())) else it }) }
    }
    var adding by remember(n.id) { mutableStateOf(false) }
    // a motion (or all motions) copied from a Motion window or another stack: pasted into this stack
        val copied = com.subspace.stickerlab.data.LabClipboard.get(androidx.compose.ui.platform.LocalContext.current).slots.collectAsState().value[com.subspace.stickerlab.data.ClipKind.MOTION]
            ?.firstOrNull()?.let { e ->
                when {
                    e.fx != null && e.fxName.isNotEmpty() && e.fxName !in NodeMotion.NOT_IN_STACK -> listOf(e.fxName to e.fx!!)
                    e.motion != null -> e.motion!!.let { mo -> mo.components().filter { it !in NodeMotion.NOT_IN_STACK }.map { it to mo.fx(it) } }
                    else -> emptyList()
                }
            }.orEmpty()
    val paste: (() -> Unit)? = if (copied.isEmpty()) null else ({
        edit(false) { mo -> copied.fold(mo) { acc, (nm, f) -> (if (nm in acc.components()) acc else acc.added(nm)).withFx(nm, f) } }
        copied.forEach { Folds.set(NodeMotion.foldKey(n, it.first), true) }
    })
    if (adding) MotionPicker(comps.toSet(), onDismiss = { adding = false }) { name ->
        adding = false
        Folds.set(NodeMotion.foldKey(n, name), true)
        edit(false) { it.added(name) }
    }
    return MotionStackActions(copied, paste) {
        // the Motion tab's add menu when the editor offers it; else a dialog
        if (stackMenu != null) stackMenu(MotionStackReq(
            comps.toSet(),
            // one edit: the one tried before out, this one in (two would start from the same graph)
            onTry = { prev, name -> edit(true) { mo -> (prev?.let { mo.removed(it) } ?: mo).added(name) } },
            onUntry = { name -> edit(true) { it.removed(name) } },
            onKeep = { name -> Folds.set(NodeMotion.foldKey(n, name), true); ed.commit() },
        )) else adding = true
    }
}

/** The motions of a Motion stack and "Add motion" (under its sockets). */
@Composable
internal fun MotionList(lay: NodeLayout, ed: NodeEd) {
    Folds.Init()
    val n = lay.n
    val density = LocalDensity.current.density
    val mo = n.motion ?: MotionSettings()
    val comps = mo.components()
    val edit: (Boolean, (MotionSettings) -> MotionSettings) -> Unit = { live, f ->
        ed.setGraph(live) { g -> g.copy(nodes = g.nodes.map { if (it.id == n.id) it.copy(motion = f(it.motion ?: MotionSettings())) else it }) }
    }
    val actions = motionStackActions(lay, ed)
    Column(Modifier.fillMaxWidth().claimsCanvas().onSizeChanged { NodeMotion.measured(n.id, it.height / density) }.stackDropZone(n.id, StackDrag.MOTION).padding(horizontal = 6.dp, vertical = 4.dp)) {
        if (comps.isEmpty()) Text(
            "No motions yet: the vector passes through.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.height(30.dp).padding(horizontal = 4.dp, vertical = 7.dp),
        )
        comps.forEachIndexed { i, name -> key(name) { MotionItem(n, mo, name, i, comps.size, ed, edit) } }
        val copied = actions.copied
        if (copied.isNotEmpty()) Row(
            Modifier.fillMaxWidth().padding(top = 4.dp).height(30.dp).clip(nodeCorners(8f))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, nodeCorners(8f))
                .clickable { actions.paste?.invoke() },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Filled.ContentPaste, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(4.dp))
            Text(if (copied.size == 1) "Paste ${NodeMotion.label(copied[0].first)}" else "Paste ${copied.size} motions", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp).height(30.dp).clip(nodeCorners(8f))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, nodeCorners(8f))
                .clickable { actions.add() },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Filled.Add, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(4.dp))
            Text("Add motion", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** One motion: its bar (fold, name, blend, on / off, menu) and, open, its settings. */
@Composable
private fun MotionItem(n: GNode, mo: MotionSettings, name: String, i: Int, count: Int, ed: NodeEd, edit: (Boolean, (MotionSettings) -> MotionSettings) -> Unit) {
    val fk = NodeMotion.foldKey(n, name)
    val open = Folds.isOpen(fk, default = false)
    val fx = mo.fx(name)
    val over = mo.blendOf(name) == MotionBlend.OVERWRITE
    val shape = nodeCorners(10f)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val tried = LocalTriedStackMotion.current == name
    Column(
        Modifier.fillMaxWidth().padding(vertical = 2.dp).grabbed(StackDrag.item == name && StackDrag.from == n.id, shape).alpha(if (StackDrag.item == name && StackDrag.from == n.id) 0.7f else 1f).clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (fx.on) 0.55f else 0.25f))
            .border(if (tried) 2.dp else 1.dp, if (tried) PreviewOrange else MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 4.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(30.dp), verticalAlignment = Alignment.CenterVertically) {
            StackDragHandle(StackDrag.MOTION, n.id, name) { to -> ed.setGraph(false) { g -> g.movedMotion(n.id, name, to) } }
            Icon(
                if (open) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowRight, if (open) "Fold" else "Unfold",
                Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).clickable { Folds.set(fk, !open) },
            )
            Icon(motionIcon(name), null, Modifier.size(14.dp), tint = if (fx.on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(4.dp))
            Text(
                "${i + 1}. ${NodeMotion.label(name)}", fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textDecoration = if (fx.on) null else TextDecoration.LineThrough,
                modifier = Modifier.weight(1f).clickable { Folds.set(fk, !open) },
            )
            // Additive / Overwrite: tap to switch
            Text(
                if (over) "=" else "+", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                    .clickable { edit(false) { it.copy(blends = it.blends + (name to if (over) MotionBlend.ADD else MotionBlend.OVERWRITE)) } }
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
            var menu by remember { mutableStateOf(false) }
            androidx.compose.foundation.layout.Box {
                Icon(Icons.Filled.MoreVert, "Motion options", Modifier.size(22.dp).clip(CircleShape).clickable { menu = true }.padding(2.dp))
                if (menu) DropdownMenu(true, { menu = false }) {
                    @Composable
                    fun item(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean = true, tint: Color = Color.Unspecified, run: () -> Unit) = DropdownMenuItem(
                        text = { Text(label, fontSize = 13.sp, color = tint) },
                        leadingIcon = { Icon(icon, null, Modifier.size(18.dp), tint = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else tint) },
                        onClick = { menu = false; run() }, enabled = enabled, modifier = Modifier.height(38.dp),
                    )
                    item("Copy (paste it in a Motion window or another stack)", Icons.Filled.ContentCopy) {
                        com.subspace.stickerlab.data.LabClipboard.get(ctx).put(
                            com.subspace.stickerlab.data.ClipEntry(com.subspace.stickerlab.data.ClipKind.MOTION, NodeMotion.label(name), "", "", fxName = name, fx = fx),
                        )
                    }
                    item("Earlier", Icons.Filled.ArrowUpward, i > 0) { edit(false) { it.moved(name, up = true) } }
                    item("Later", Icons.Filled.ArrowDownward, i < count - 1) { edit(false) { it.moved(name, up = false) } }
                    Text(
                        if (over) "= Overwrite: forgets the motions above" else "+ Additive: on top of the motions above", fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).width(200.dp),
                    )
                    item("Remove", Icons.Filled.Delete, tint = Color(0xFFE5484D)) { edit(false) { it.removed(name) } }
                }
            }
            Switch(fx.on, { on -> edit(false) { it.switched(name, on) } }, Modifier.scale(0.6f).size(width = 40.dp, height = 26.dp))
        }
        if (!open) return@Column
        val setFx: (Fx, Boolean) -> Unit = { f, live -> edit(live) { it.withFx(name, f) } }
        for (p in NodeMotion.params(name)) {
            ParamControl(p, NodeMotion.get(fx, p.key, p.default), { v -> setFx(NodeMotion.set(fx, p.key, v), true) }, ed.commit, null)
        }
        CompactSlider("Time offset", fx.offset, 0f..1f, 0f, { v -> setFx(fx.copy(offset = v), true) }, ed.commit)
        Spacer(Modifier.height(4.dp))
    }
}

/**
 * A motion stack asks for a motion: [added] are in it already. As the add menus do: [onTry] puts
 * one in for a look (the one tried before out), [onUntry] takes it out again, [onKeep] keeps it (one undo step).
 */
internal class MotionStackReq(
    val added: Set<String>,
    val onTry: (prev: String?, name: String) -> Unit,
    val onUntry: (String) -> Unit,
    val onKeep: (String) -> Unit,
)

/** Opens the Motion tab's add menu for a motion stack (set by the editor screen). */
/** The motion being tried from the add-motion menu of a Motion stack (marked like the menu's tried motion). */
internal val LocalTriedStackMotion = androidx.compose.runtime.compositionLocalOf<String?> { null }
internal val LocalStackMotionMenu = androidx.compose.runtime.compositionLocalOf<((MotionStackReq) -> Unit)?> { null }

/** The motions to add to a stack (as the Motion tab's menu, without previews). */
@Composable
private fun MotionPicker(added: Set<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var refused by remember { mutableStateOf(false) }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp, modifier = Modifier.padding(16.dp).fillMaxWidth().heightIn(max = 620.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Add to the motion stack", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                MenuSearchField(query, { query = it }, "Search motions", Modifier.fillMaxWidth().padding(vertical = 6.dp))
                if (refused) Text(
                    "Motions that follow a target, paths and bones can't go in a Motion stack.", fontSize = 11.sp, color = Color(0xFFE5484D), modifier = Modifier.padding(bottom = 4.dp),
                )
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    AddMotionGrid(emptyMap(), added, allPages = true, query = query) { name ->
                        if (name in NodeMotion.NOT_IN_STACK || name in added) refused = name in NodeMotion.NOT_IN_STACK else onPick(name)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onDismiss) { Text("Close") } }
            }
        }
    }
}
