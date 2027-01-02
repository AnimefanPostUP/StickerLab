package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.FrameTrace
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.RenderStep
import com.subspace.stickerlab.data.RenderSteps
import com.subspace.stickerlab.data.SceneLinks
import kotlin.math.roundToInt

/** The views of Layers › Debug. */
internal enum class DebugView(val label: String) { FRAME("Frame"), PATH("Path"), ORDER("Order"), STEPS("Steps"), LINKS("Links") }

/** What the frame debugger's lists show beside the names; those switched off are kept in the app settings by name. */
internal enum class DebugInfo(val label: String) {
    TIME("Times"), BLEND("Blend mode"), OPACITY("Opacity"), NUMBER("Step numbers"), REPEATS("Repeats"), WIRES("Wires"), ANCHOR("Render anchor"), PICTURES("Pictures"), SWITCH("On / off button"), JUMP("Jump button"),
}

/** What of [DebugInfo] is on. */
internal class DebugLook(private val hidden: Set<String>) { fun has(i: DebugInfo) = i.name !in hidden }

/** Where a jump button goes: an element, or one of its effects. */
internal data class DebugJump(val elementId: String, val modId: String? = null)

/** The element an effect of [n] really belongs to (one of an FX Bundle is drawn on another), else [n]'s own. */
internal fun jumpOf(doc: AnimDoc, n: FrameTrace.Node): DebugJump? {
    val m = n.fx ?: return n.elementId?.takeIf { doc.element(it) != null }?.let { DebugJump(it) }
    val all = doc.elements + doc.camera
    val owner = all.firstOrNull { it.id == n.elementId && it.mod(m.id) != null } ?: all.firstOrNull { it.mod(m.id) != null }
    return owner?.let { DebugJump(it.id, m.id) } ?: n.elementId?.let { DebugJump(it) }
}

internal fun nameOf(doc: AnimDoc, n: FrameTrace.Node): String {
    val el = (if (n.elementId == doc.camera.id) doc.camera else doc.element(n.elementId))?.let { it.name.ifBlank { it.kind.label } } ?: ""
    return when (n.kind) {
        FrameTrace.Kind.FRAME -> "Frame"
        FrameTrace.Kind.ELEMENT -> el
        FrameTrace.Kind.GROUP -> "$el: ${n.renderStep?.label ?: "Group"}"
        FrameTrace.Kind.EFFECT -> n.fx?.title ?: "Effect"
        FrameTrace.Kind.GRAB -> "$el (read by an effect)"
        else -> n.kind.label + if (el.isEmpty()) "" else ": $el"
    }
}

private fun iconOf(doc: AnimDoc, n: FrameTrace.Node): ImageVector = when (n.kind) {
    FrameTrace.Kind.FRAME, FrameTrace.Kind.SCENE -> Icons.Filled.Movie
    FrameTrace.Kind.EFFECT -> Icons.Filled.AutoAwesome
    FrameTrace.Kind.CUT -> Icons.Filled.ContentCut
    FrameTrace.Kind.GROUP, FrameTrace.Kind.DEPTH -> Icons.Filled.Layers
    else -> doc.element(n.elementId)?.let { kindIcon(it.kind, true) } ?: Icons.Filled.Layers
}

internal fun percentOf(o: Float) = "${(o * 100).roundToInt()} %"

/** The blend mode and the opacity, as [look] wants them. */
@Composable
internal fun BlendText(look: DebugLook, blend: String, opacity: Float) {
    val t = listOfNotNull(blend.takeIf { look.has(DebugInfo.BLEND) && it.isNotEmpty() }, percentOf(opacity).takeIf { look.has(DebugInfo.OPACITY) }).joinToString(" ")
    if (t.isNotEmpty()) Text(t, fontSize = 9.sp, color = MaterialTheme.colorScheme.tertiary, maxLines = 1, modifier = Modifier.padding(horizontal = 3.dp))
}

/** A small button at the end of a row. */
@Composable
internal fun RowButton(icon: ImageVector, label: String, tint: Color = MaterialTheme.colorScheme.primary, onClick: () -> Unit) =
    Box(Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Icon(icon, label, Modifier.size(14.dp), tint = tint) }

/** On / off and Jump for [to], as [look] wants them. */
@Composable
internal fun RowButtons(look: DebugLook, doc: AnimDoc, vm: EditorViewModel, to: DebugJump?, onJump: (DebugJump) -> Unit) {
    if (to == null) return
    val el = if (to.elementId == doc.camera.id) doc.camera else doc.element(to.elementId) ?: return
    val m = to.modId?.let { el.mod(it) }
    if (look.has(DebugInfo.SWITCH) && (m != null || to.modId == null)) {
        val on = m?.on ?: el.visible
        RowButton(if (on) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, if (on) "Switch off" else "Switch on", MaterialTheme.colorScheme.onSurfaceVariant) {
            vm.edit { d -> d.updateElement(el.id) { e -> if (m == null) e.copy(visible = !e.visible) else e.updateMod(m.id) { it.copy(on = !it.on) } } }
        }
    }
    if (look.has(DebugInfo.JUMP)) RowButton(Icons.Filled.ArrowOutward, "Go to " + (m?.title ?: el.name.ifBlank { el.kind.label })) { onJump(to) }
}

/** Which infos and buttons the debugger's lists show. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DebugSettings(look: DebugLook, vm: EditorViewModel) = FlowRow(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    DebugInfo.entries.forEach { i ->
        FilterChip(look.has(i), { vm.appPrefs.update { p -> p.copy(debugHidden = if (look.has(i)) p.debugHidden + i.name else p.debugHidden - i.name) } }, label = { Text(i.label, fontSize = 11.sp) }, modifier = Modifier.height(30.dp).toggleMark(look.has(i)))
    }
}

private const val MOST_ROWS = 300
private const val MOST_LANES = 6

/** A node of the path with how many of the same come right after another. */
internal class PathRow(val node: FrameTrace.Node, val depth: Int, val times: Int)

/**
 * The path of a frame: [FrameTrace.all], with copies of one element that follow each other as one row. With [wires], what is in
 * a picture that is drawn again is left out where a wire shows it.
 */
internal fun pathRows(trace: FrameTrace, wires: PathWires? = null): List<PathRow> {
    val out = ArrayList<PathRow>()
    fun go(n: FrameTrace.Node, d: Int, times: Int) {
        val again = PathWires.chain(n).any { with(PathWires) { it.again } }
        out += PathRow(n, d, times)
        var i = 0
        while (i < n.children.size) {
            val c = n.children[i]
            if (wires != null && again && !wires.shows(c)) { i++; continue }
            var j = i + 1
            if (c.kind != FrameTrace.Kind.EFFECT) while (j < n.children.size && n.children[j].let { it.kind == c.kind && it.elementId == c.elementId && it.renderStep == c.renderStep }) j++
            go(c, d + 1, j - i)
            i = j
        }
    }
    go(trace.root, 0, 1)
    return out
}

/** Path: what draws what, with everything that is drawn more than once. */
@Composable
internal fun DebugPath(doc: AnimDoc, trace: FrameTrace, look: DebugLook, vm: EditorViewModel, onJump: (DebugJump) -> Unit) {
    val c = MaterialTheme.colorScheme
    val wired = look.has(DebugInfo.WIRES)
    val plan = remember(trace) { PathWires(trace) }
    val all = remember(plan, wired) { pathRows(trace, plan.takeIf { wired }) }
    val rows = remember(all) { all.take(MOST_ROWS) }
    val picked by vm.debugStep.collectAsState()
    val pickedNode = picked?.let { no -> trace.steps.getOrNull(no - 1) }?.let { it.from ?: it.row }
    val place = remember(rows) { java.util.IdentityHashMap<FrameTrace.Node, Int>().apply { rows.forEachIndexed { i, r -> put(r.node, i) } } }
    val parents = remember(rows) { rows.map { r -> r.node.parent?.let { place[it] } ?: -1 } }
    val at = remember(rows) { mutableStateMapOf<Int, Float>() }
    val drawn = remember(rows, plan, pickedNode, wired) {
        val readers = if (!wired) emptyList() else plan.byReader.mapNotNull { (n, w) ->
            val from = place[n] ?: return@mapNotNull null
            val ends = w.mapNotNull { e -> place[e.target]?.let { DrawnWire.End(it, e.moments, pickedNode != null && (n === pickedNode || e.target === pickedNode)) } }
            if (ends.isEmpty()) null else from to ends
        }
        val lanes = PathWires.lanes(readers.map { (f, e) -> minOf(f, e.minOf { it.row })..maxOf(f, e.maxOf { it.row }) }, MOST_LANES)
        readers.mapIndexed { i, (f, e) -> DrawnWire(f, lanes[i], PathWires.ink(i), e) }
    }
    val lanes = (drawn.maxOfOrNull { it.lane } ?: -1) + 1
    val draws = remember(trace) { trace.draws() }
    Text(
        "${trace.steps.size} steps · ${draws.size} elements, drawn ${draws.values.sum()} times" + if (trace.cut) " (more than is listed)" else "",
        fontSize = 11.sp, color = c.primary, modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 4.dp),
    )
    Column(Modifier.fillMaxWidth().pathWires(drawn, lanes, rows.map { it.depth.coerceAtMost(12) }, parents, at, c.outline.copy(alpha = 0.55f), pickedNode != null)) {
        rows.forEachIndexed { i, r ->
            val n = r.node
            val again = with(PathWires) { n.again }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 24.dp).onPlaced { at[i] = it.positionInParent().y + it.size.height / 2f }.clip(RoundedCornerShape(4.dp))
                    .background(if (n === pickedNode) c.primary.copy(alpha = 0.18f) else if (again) c.tertiaryContainer.copy(alpha = 0.35f) else Color.Transparent)
                    .clickable { trace.stepOf(n)?.let { vm.pickDebugStep(it.no) } }
                    .padding(start = (lanes * PATH_LANE + r.depth.coerceAtMost(12) * PATH_INDENT).dp, end = 2.dp).alpha(if (n.nothing) 0.45f else 1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(iconOf(doc, n), null, Modifier.size(12.dp), tint = if (n.kind == FrameTrace.Kind.EFFECT) c.tertiary else c.onSurfaceVariant)
                Spacer(Modifier.width(3.dp))
                Column(Modifier.weight(1f)) {
                    Text(nameOf(doc, n), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val total = n.elementId?.takeIf { n.kind == FrameTrace.Kind.ELEMENT }?.let { draws[it] } ?: 0
                    val notes = if (!look.has(DebugInfo.REPEATS)) emptyList() else listOfNotNull(
                        "×${r.times} copies".takeIf { r.times > 1 },
                        "×${n.redraws} from other moments".takeIf { n.redraws > 0 },
                        "$total times in this frame".takeIf { total > r.times },
                        n.time?.takeIf { n.kind != FrameTrace.Kind.ELEMENT || r.times == 1 }?.let { "at ${percentOf(it)} of the loop" }?.takeIf { n.kind != FrameTrace.Kind.GROUP },
                        if (wired) plan.to(n).filter { !it.moments }.takeIf { it.isNotEmpty() }?.let { w -> (if (PathWires.chain(n).any { with(PathWires) { it.again } }) "only drawn for " else "rerendered by ") + w.map { nameOf(doc, it.reader) }.distinct().joinToString(", ") } else null,
                        "drew nothing".takeIf { n.nothing },
                    )
                    if (notes.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                        if (r.times > 1 || n.redraws > 0 || total > r.times) { Icon(Icons.Filled.Repeat, null, Modifier.size(9.dp), tint = c.primary); Spacer(Modifier.width(2.dp)) }
                        Text(notes.joinToString(" · "), fontSize = 9.sp, color = c.primary, maxLines = 2, lineHeight = 11.sp)
                    }
                }
                trace.stepOf(n)?.let { s ->
                    BlendText(look, s.blend, s.opacity)
                    if (look.has(DebugInfo.NUMBER)) StepNumber(s.no)
                }
                if (look.has(DebugInfo.TIME)) Text("%.1f".format(n.ns / 1e6), fontSize = 9.sp, color = c.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(30.dp))
                RowButtons(look, doc, vm, jumpOf(doc, n), onJump)
            }
        }
    }
    if (all.size > MOST_ROWS) Hint("${all.size - MOST_ROWS} more.")
    Hint(
        "What is drawn for this frame, each with what it needs inside it. ×: copies right after one another; from other moments: an effect puts the element in again as it is at other times " +
            "(afterimages, trails); colored rows are pictures that are drawn once more because an effect reads them. " +
            "Wires go from an effect (dot) to every layer and effect it makes draw again (arrow); dashed: as it is at other moments. Tap one to see the frame at that step. Drawn on the CPU with nothing kept: " +
            "the preview takes from its memory what did not change.",
    )
}

@Composable
private fun StepNumber(no: Int) = Text(
    "$no", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer, textAlign = TextAlign.Center,
    modifier = Modifier.padding(horizontal = 2.dp).widthIn(min = 18.dp).clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 3.dp),
)

/** Order: every step in the order it is drawn, onto what, and when it gets into the frame. */
@Composable
internal fun DebugOrder(doc: AnimDoc, trace: FrameTrace, look: DebugLook, vm: EditorViewModel, onJump: (DebugJump) -> Unit) {
    val c = MaterialTheme.colorScheme
    val picked by vm.debugStep.collectAsState()
    trace.steps.take(MOST_ROWS).forEach { s ->
        val n = s.from ?: s.row
        val fx = s.kind == FrameTrace.StepKind.EFFECT
        Row(
            Modifier.fillMaxWidth().heightIn(min = 30.dp).clip(RoundedCornerShape(4.dp)).background(if (picked == s.no) c.secondaryContainer else Color.Transparent)
                .clickable { vm.pickDebugStep(s.no) }.padding(horizontal = 2.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (look.has(DebugInfo.NUMBER)) StepNumber(s.no)
            Icon(iconOf(doc, n), null, Modifier.padding(horizontal = 3.dp).size(13.dp), tint = if (fx) c.tertiary else c.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(
                    when (s.kind) { FrameTrace.StepKind.PICTURE -> "${nameOf(doc, n)}: own picture"; else -> nameOf(doc, n) },
                    fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (s.kind == FrameTrace.StepKind.PUT) FontWeight.SemiBold else FontWeight.Normal,
                )
                Text(whereTo(doc, trace, s, look), fontSize = 9.sp, lineHeight = 11.sp, color = c.onSurfaceVariant)
            }
            if (s.kind != FrameTrace.StepKind.PICTURE) BlendText(look, s.blend, s.opacity)
            RowButtons(look, doc, vm, jumpOf(doc, n), onJump)
        }
    }
    if (trace.steps.size > MOST_ROWS) Hint("${trace.steps.size - MOST_ROWS} more.")
    Hint("The steps in the order they are drawn. An effect is drawn and blended onto its element's picture in its own step; it gets into the frame with that picture, later: with the element, or with the group it is in (its Render anchor).")
}

/** What step [s] goes onto, and the step from which it is in the frame. */
internal fun whereTo(doc: AnimDoc, trace: FrameTrace, s: FrameTrace.Step, look: DebugLook): String {
    val way = trace.way(s.row)
    val inFrame = way.lastOrNull()?.takeIf { it.row === trace.root }
    val from = s.from
    val anchor = from?.fx?.let { m -> (if (from.elementId == doc.camera.id) null else doc.element(from.elementId))?.takeIf { e -> e.mods.any { it.id == m.id } }?.let { RenderSteps.of(it, m) } }
    return listOfNotNull(
        when {
            s.row === trace.root -> "into the frame"
            s.kind == FrameTrace.StepKind.PICTURE -> null
            else -> "onto ${nameOf(doc, s.row)}"
        },
        when {
            s.row === trace.root -> null
            inFrame != null -> "in the frame at step ${inFrame.no}"
            else -> "not in the frame itself"
        },
        anchor?.takeIf { look.has(DebugInfo.ANCHOR) && it != RenderStep.OWN }?.let { "anchor: ${it.label}" },
    ).joinToString(" · ")
}

/** Steps: a row of pictures for every picture that is put together, the frame first, then what goes into it. */
@Composable
internal fun DebugSteps(doc: AnimDoc, trace: FrameTrace, look: DebugLook, vm: EditorViewModel, onJump: (DebugJump) -> Unit) {
    val c = MaterialTheme.colorScheme
    val picked by vm.debugStep.collectAsState()
    val rows = remember(trace) { trace.all().filter { it.first.steps.isNotEmpty() } }
    rows.take(MOST_STRIPS).forEach { (n, depth) ->
        Column(Modifier.fillMaxWidth().padding(start = (depth.coerceAtMost(5) * 6).dp, top = 4.dp).clip(RoundedCornerShape(8.dp)).background(c.surfaceVariant.copy(alpha = 0.4f)).padding(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(iconOf(doc, n), null, Modifier.size(13.dp), tint = c.primary)
                Text(nameOf(doc, n), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 4.dp))
                trace.stepOf(n)?.let { s -> Text("→ ${nameOf(doc, s.row)}", fontSize = 9.sp, color = c.onSurfaceVariant, maxLines = 1); if (look.has(DebugInfo.NUMBER)) StepNumber(s.no) }
                RowButtons(look, doc, vm, jumpOf(doc, n), onJump)
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.Bottom) {
                n.steps.take(MOST_IN_STRIP).forEachIndexed { i, s ->
                    if (i > 0 || s.kind != FrameTrace.StepKind.PICTURE) Column(Modifier.widthIn(min = 26.dp).padding(horizontal = 2.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (look.has(DebugInfo.BLEND) && s.blend.isNotEmpty()) Text(s.blend, fontSize = 8.sp, lineHeight = 9.sp, color = c.tertiary, maxLines = 1)
                        Text("→", fontSize = 15.sp, lineHeight = 15.sp, color = c.tertiary)
                        if (look.has(DebugInfo.OPACITY)) Text(percentOf(s.opacity), fontSize = 8.sp, lineHeight = 9.sp, color = c.tertiary, maxLines = 1)
                    }
                    DebugStepTile(doc, s, look, picked == s.no) { vm.pickDebugStep(s.no) }
                }
            }
        }
    }
    if (rows.size > MOST_STRIPS) Hint("${rows.size - MOST_STRIPS} more.")
    Hint("Each row is one picture as it is put together: first the frame, then what goes into it, with the blend mode on the arrows. Tap a picture to see it large in the preview, with its details.")
}

private const val MOST_STRIPS = 60
private const val MOST_IN_STRIP = 60

@Composable
private fun DebugStepTile(doc: AnimDoc, s: FrameTrace.Step, look: DebugLook, on: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val name = if (s.from == null) "Picture" else nameOf(doc, s.from!!)
    val shape = RoundedCornerShape(6.dp)
    Column(Modifier.width(66.dp).clip(shape).clickable(onClick = onClick).semantics { contentDescription = "Step ${s.no}" }, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(name, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (on) c.primary else c.onSurface)
        if (look.has(DebugInfo.PICTURES)) Box(Modifier.size(66.dp).clip(shape).background(Color(0xFF2E2E38)).border(if (on) 2.dp else 1.dp, if (on) PreviewOrange else c.outlineVariant, shape)) {
            s.picture?.let { p -> val img = remember(p) { p.asImageBitmap() }; Image(img, null, Modifier.size(66.dp)) }
            if (look.has(DebugInfo.NUMBER)) Box(Modifier.align(Alignment.BottomEnd).padding(2.dp)) { StepNumber(s.no) }
        } else if (look.has(DebugInfo.NUMBER)) StepNumber(s.no)
    }
}

/** Links: per element how many things take something from it and how many it takes, unfolded with a jump to the other end of each. */
@Composable
internal fun DebugLinks(doc: AnimDoc, look: DebugLook, vm: EditorViewModel, onJump: (DebugJump) -> Unit) {
    val c = MaterialTheme.colorScheme
    val links = remember(doc) { SceneLinks.of(doc) }
    var open by remember { mutableStateOf(setOf<String?>()) }
    Text(
        if (links.isEmpty()) "Nothing in this scene is linked." else "${links.size} link${if (links.size == 1) "" else "s"} · " + links.groupingBy { it.kind }.eachCount().entries.joinToString(" · ") { "${it.key} ${it.value}" },
        fontSize = 11.sp, color = c.primary, modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 4.dp),
    )
    val els = (doc.elements + doc.camera).filter { e -> links.any { it.source.elementId == e.id || it.target.elementId == e.id } }
    @Composable fun section(id: String?, title: String, icon: ImageVector) {
        val from = links.filter { it.source.elementId == id && (id != null || it.source.label.isNotEmpty()) }
        val into = if (id == null) emptyList() else links.filter { it.target.elementId == id }
        if (from.isEmpty() && into.isEmpty()) return
        val on = id in open
        val sel = id != null && vm.ui.value.selectedId == id
        val ink = c.onSecondaryContainer
        Row(
            Modifier.fillMaxWidth().padding(top = 3.dp).height(32.dp).clip(RoundedCornerShape(8.dp)).background(if (sel) c.secondaryContainer else c.surfaceVariant.copy(alpha = 0.4f))
                .clickable { open = if (on) open - id else open + id }.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, null, Modifier.size(14.dp), tint = c.onSurfaceVariant)
            Text(title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (sel) ink else c.onSurface, modifier = Modifier.weight(1f))
            Text("source of ${from.size}", fontSize = 10.sp, color = if (sel) ink.copy(alpha = if (from.isEmpty()) 0.5f else 1f) else if (from.isEmpty()) c.outline else c.primary)
            if (id != null) Text("target of ${into.size}", fontSize = 10.sp, color = if (sel) ink.copy(alpha = if (into.isEmpty()) 0.5f else 1f) else if (into.isEmpty()) c.outline else c.tertiary)
            if (id != null) RowButtons(look, doc, vm, DebugJump(id), onJump)
        }
        if (on) {
            LinkLines(doc, "Gives", from, look, vm, onJump) { it.target }
            LinkLines(doc, "Takes from", into, look, vm, onJump) { it.source }
        }
    }
    els.forEach { e -> section(e.id, e.name.ifBlank { e.kind.label }, kindIcon(e.kind, true)) }
    section(null, "Globals and fixed anchors", Icons.Filled.Layers)
    Hint("Everything that takes something from another part of the scene: links, linked elements, anchors, globals, grab writes and masks, elements used as a shape or as particles, FX Bundles. Tap an element for the list.")
}

@Composable
private fun LinkLines(doc: AnimDoc, title: String, list: List<SceneLinks.Link>, look: DebugLook, vm: EditorViewModel, onJump: (DebugJump) -> Unit, other: (SceneLinks.Link) -> SceneLinks.End) {
    if (list.isEmpty()) return
    val c = MaterialTheme.colorScheme
    Text(title, fontSize = 10.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 14.dp, top = 3.dp))
    list.take(MOST_ROWS).forEach { l ->
        val o = other(l)
        val own = if (o === l.source) l.target else l.source
        Row(Modifier.fillMaxWidth().heightIn(min = 28.dp).padding(start = 14.dp).alpha(if (l.on) 1f else 0.5f), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text((if (o === l.source) "← " else "→ ") + o.label, fontSize = 11.sp, maxLines = 2, lineHeight = 13.sp)
                Text(listOf(l.kind, l.what, own.label.takeIf { own.modId != null || l.kind == "Link" || l.kind == "Global" }.orEmpty(), if (l.on) "" else "off").filter { it.isNotEmpty() }.joinToString(" · "), fontSize = 9.sp, lineHeight = 11.sp, color = c.onSurfaceVariant)
            }
            RowButtons(look, doc, vm, o.elementId?.let { DebugJump(it, o.modId) }, onJump)
        }
    }
}

/** What the HoverPanel of the picked step [no] shows: its details, and where to go from here. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DebugStepDetails(doc: AnimDoc, trace: FrameTrace, no: Int, look: DebugLook, vm: EditorViewModel, onView: (DebugView) -> Unit, onJump: (DebugJump) -> Unit) {
    val s = trace.steps.getOrNull(no - 1) ?: return
    val c = MaterialTheme.colorScheme
    val n = s.from ?: s.row
    @Composable fun line(k: String, v: String) = Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text(k, fontSize = 12.sp, color = c.onSurfaceVariant, modifier = Modifier.width(110.dp)); Text(v, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.weight(1f))
    }
    line("Kind", if (s.kind == FrameTrace.StepKind.PICTURE) "Own picture" else n.kind.label)
    line("Goes", whereTo(doc, trace, s, DebugLook(emptySet())))
    if (s.kind != FrameTrace.StepKind.PICTURE) line("Blended in", "${s.blend}, ${percentOf(s.opacity)}")
    val way = trace.way(s.row)
    if (way.isNotEmpty()) line("Then", way.joinToString("\n") { "Step ${it.no}: ${nameOf(doc, it.from ?: it.row)} into ${nameOf(doc, it.row)} (${it.blend}, ${percentOf(it.opacity)})" })
    line("Took", "%.1f ms".format(n.ns / 1e6) + if (n.children.isEmpty()) "" else " with ${n.children.size} inside it")
    if (n.redraws > 0) line("Redrawn", "${n.redraws} times at other moments of the loop")
    n.elementId?.let { id -> trace.draws()[id]?.takeIf { it > 1 } }?.let { line("Element drawn", "$it times in this frame") }
    PathWires(trace).let { w ->
        fun names(l: List<PathWires.Wire>, of: (PathWires.Wire) -> FrameTrace.Node) = l.filter { !it.moments }.groupBy({ nameOf(doc, of(it)) }, { it.times }).entries.joinToString(", ") { (k, v) -> if (v.sum() > 1) "$k ×${v.sum()}" else k }
        names(w.from(n)) { it.target }.let { if (it.isNotEmpty()) line("Rerenders", it) }
        names(w.to(n)) { it.reader }.let { if (it.isNotEmpty()) line("Rerendered by", it) }
    }
    n.time?.let { line("Moment", "${percentOf(it)} of the loop") }
    n.elementId?.let { id ->
        val l = SceneLinks.of(doc)
        val from = l.count { it.source.elementId == id }; val into = l.count { it.target.elementId == id }
        if (from + into > 0) line("Links", "source of $from, target of $into")
    }
    FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        @Composable fun go(label: String, onClick: () -> Unit) = FilledTonalButton(onClick, Modifier.height(32.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) { Text(label, fontSize = 12.sp, maxLines = 1) }
        val to = jumpOf(doc, n)
        if (to?.modId != null) go("Edit the effect") { onJump(to) }
        to?.let { go("Edit the element") { onJump(DebugJump(it.elementId)) } }
        DebugView.entries.filter { it != DebugView.FRAME && it.ordinal != vm.debugView.value }.forEach { v -> go("Show in ${v.label}") { onView(v) } }
        trace.steps.getOrNull(no - 2)?.let { go("← Step ${it.no}") { vm.pickDebugStep(it.no) } }
        trace.steps.getOrNull(no)?.let { go("Step ${it.no} →") { vm.pickDebugStep(it.no) } }
    }
}
