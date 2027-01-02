package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.SourceNodes
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectMask
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.Masks
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.ShapeSpecs
import com.subspace.stickerlab.ui.common.toggleMark

/** Opens what picks the source of a Source or Setting value node (by its id). */
internal val LocalNodeSource = compositionLocalOf<((String) -> Unit)?> { null }

private fun nameOf(e: Element) = e.name.ifBlank { e.kind.label }

/** What node [n] ([SourceNodes.TYPES]) is from, in short; null = nothing is picked. */
internal fun sourceName(n: GNode, m: Effect, doc: AnimDoc): String? {
    if (n.type == SourceNodes.SETTING) return n.ref.takeIf { it.isNotEmpty() && Props.exists(doc, it) }?.let { pinName(doc, it) ?: Props.label(doc, it) }
    val k = SourceNodes.asMask(m, n); val from = k.i(Masks.SOURCE)
    return when (from) {
        Masks.FROM_PICKED -> doc.element(n.ref)?.let(::nameOf)
        Masks.FROM_GRAB, Masks.FROM_BUFFER -> n.ref.ifEmpty { null }
        Masks.FROM_EFFECT -> (doc.elements + doc.camera).firstNotNullOfOrNull { e -> e.mods.firstOrNull { Props.mod(e.id, it.id) == n.ref }?.title }
        else -> Masks.spec.param(Masks.SOURCE)!!.options.getOrNull(from)
    }
}

private fun pinName(doc: AnimDoc, path: String) = doc.globals.firstOrNull { it.path == path }?.label?.ifBlank { null }

/** On the card of a Source or Setting value node: what it is from; a tap picks it. */
@Composable
internal fun SourceRow(n: GNode, ed: NodeEd) {
    val open = LocalNodeSource.current
    val name = sourceName(n, ed.mod(), ed.doc)
    Box(Modifier.fillMaxWidth().height(NodeLayout.PROP.dp).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(
            (name ?: if (n.type == SourceNodes.SETTING) "Pick a setting" else "Pick its source") + " ▾", fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (name == null) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth().clip(nodeCorners(4f)).background(MaterialTheme.colorScheme.surfaceContainerHighest).clickable { open?.invoke(n.id) }.padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}

/** What node [n] of [m] is from: the Mask's selector for a Source, all settings there are for a Setting value. */
@Composable
internal fun NodeSourcePick(n: GNode, m: Effect, elId: String, doc: AnimDoc, set: (Effect, Boolean) -> Unit, commit: () -> Unit) {
    if (n.type == SourceNodes.SETTING) {
        SettingTiles(n.ref, elId, doc) { path -> m.graph?.let { g -> set(m.copy(graph = g.copy(nodes = g.nodes.map { if (it.id == n.id) it.copy(ref = path) else it })), false) } }
        return
    }
    val mask = remember(m, n) { SourceNodes.asMask(m, n) }
    fun put(k: Effect, live: Boolean) = set(SourceNodes.withMask(m, n.id, k), live)
    MaskFromTiles(mask, elId, doc, commit, "it is empty") { k, live -> put(k, live) }
    for (key in listOf("place", Masks.HIDE)) {
        val p = Masks.spec.param(key)!!
        // (the effect before is always drawn)
        if (p.visible?.invoke { k -> mask.p(k) } == false || key == Masks.HIDE && mask.i(Masks.SOURCE) == Masks.FROM_EFFECT_BEFORE) continue
        ParamControl(
            if (key == Masks.HIDE) p.copy(label = "Hide what it is from") else p, mask.p(key),
            { v -> put(mask.copy(params = mask.params + (key to v)), true) }, commit, Props.modParam(elId, m.id, NodeGraph.key(n.id, key)),
        )
    }
}

/** The same among the settings of its effect ([NodeGraph.exposed]). */
@Composable
internal fun NodeSourceInput(n: GNode, m: Effect, elId: String, doc: AnimDoc, set: (Effect, Boolean) -> Unit, commit: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text(n.title(com.subspace.stickerlab.anim.NodeLib.of(n)?.label ?: n.type), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        NodeSourcePick(n, m, elId, doc, set, commit)
    }
}

/** Settings that belong together: an effect's, a shape's, an element's place. */
private class SettingGroup(val name: String, val of: String, val list: List<Pair<String, String>>)

private enum class SettingKind(val label: String, val color: Color, val none: String) {
    PINNED("Pinned", Color(0xFFFFB300), "Nothing is pinned yet: hold a setting, then Pin"),
    EFFECT("Effect", Color(0xFFEC6BB0), "There is no other effect yet"),
    SHAPE("Shape", Color(0xFF66BB6A), "There is no Shape in the scene yet"),
    ELEMENT("Element", Color(0xFF29B6F6), "There is no element yet"),
}

private fun settings(kind: SettingKind, elId: String, doc: AnimDoc): List<SettingGroup> {
    // (this element first)
    val all = (doc.elements + doc.camera).sortedByDescending { it.id == elId }
    return when (kind) {
        SettingKind.PINNED -> doc.globals.filter { Props.type(it.path) == Props.Type.NUMBER && Props.exists(doc, it.path) }
            .map { it.path to it.label.ifBlank { Props.label(doc, it.path) } }.let { if (it.isEmpty()) emptyList() else listOf(SettingGroup("Library › Globals", "", it)) }
        SettingKind.EFFECT -> all.flatMap { e -> e.mods.filter { it.type != EffectType.GRAB_PASS }.map { m ->
            val own = m.spec.params.filter { it.kind != ParamKind.BOOL && it.visible?.invoke { k -> m.p(k) } != false }.map { Props.modParam(e.id, m.id, it.key) to it.label }
            // (a Node effect: its Inputs)
            val ins = m.graph?.let(::exposedFields).orEmpty().filter { it.sock.type != com.subspace.stickerlab.anim.ST.COLOR }.map { Props.modParam(e.id, m.id, it.key) to it.label }
            SettingGroup(m.title, nameOf(e), own + ins + (Props.modParam(e.id, m.id, Props.OPACITY_SPEC.key) to Props.OPACITY_SPEC.label))
        } }
        SettingKind.SHAPE -> all.filter { it.kind == ElementKind.SHAPE }.map { e -> SettingGroup(nameOf(e), "", ShapeSpecs.params.filter { p -> p.kind != ParamKind.BOOL && p.visible?.invoke { k -> Props.number(doc, Props.shape(e.id, k)) ?: 0f } != false }.map { Props.shape(e.id, it.key) to it.label }) }
        SettingKind.ELEMENT -> all.map { e -> SettingGroup(nameOf(e), e.kind.label, Props.transformSpecs.filter { Props.number(doc, Props.transform(e.id, it.key)) != null }.map { Props.transform(e.id, it.key) to it.label }) }
    }.filter { it.list.isNotEmpty() }
}

/** Every number of the scene to pick one from, [now] the picked one: what kind of thing it belongs to (as the Mask's sources), which one, and which of its settings. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingTiles(now: String, elId: String, doc: AnimDoc, onPick: (String) -> Unit) {
    val lists = remember(doc, elId) { SettingKind.entries.associateWith { settings(it, elId, doc) } }
    var kind by remember { mutableStateOf(SettingKind.entries.firstOrNull { k -> now.isNotEmpty() && lists.getValue(k).any { g -> g.list.any { it.first == now } } } ?: SettingKind.entries.firstOrNull { lists.getValue(it).isNotEmpty() } ?: SettingKind.EFFECT) }
    val groups = lists.getValue(kind)
    var open by remember(kind) { mutableStateOf(groups.indexOfFirst { g -> g.list.any { it.first == now } }.coerceAtLeast(0)) }
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SettingKind.entries.forEach { k ->
                val on = k == kind
                Box(Modifier.weight(1f).height(28.dp).clip(RoundedCornerShape(14.dp)).background(if (on) k.color else k.color.copy(alpha = 0.16f)).clickable { kind = k }, contentAlignment = Alignment.Center) {
                    Text(k.label, fontSize = 11.sp, maxLines = 1, fontWeight = FontWeight.Medium, color = if (on) (if (k.color.luminance() > 0.45f) Color.Black else Color.White) else c.onSurface)
                }
            }
        }
        if (groups.isEmpty()) Hint(kind.none)
        groups.forEachIndexed { i, g ->
            val shown = i == open; val has = g.list.any { it.first == now }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(c.surfaceContainerHigh).border(1.dp, if (has) kind.color else c.outlineVariant, RoundedCornerShape(8.dp))) {
                Row(Modifier.fillMaxWidth().clickable { open = if (shown) -1 else i }.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(g.name, Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(g.of, fontSize = 10.sp, color = c.onSurfaceVariant, maxLines = 1)
                    Text(if (shown) "  ▴" else "  ▾", fontSize = 12.sp, color = c.onSurfaceVariant)
                }
                if (shown) FlowRow(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for ((path, name) in g.list) {
                        val on = path == now
                        Column(
                            Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) kind.color.copy(alpha = 0.3f) else c.surfaceContainerHighest).toggleMark(on).clickable { onPick(path) }.padding(horizontal = 9.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(name, fontSize = 11.sp, maxLines = 1)
                            Text("%.2f".format(Props.number(doc, path) ?: 0f), fontSize = 9.sp, color = c.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
