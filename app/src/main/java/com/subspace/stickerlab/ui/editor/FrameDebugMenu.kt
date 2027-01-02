package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element

/** The elements drawn, back to front, as the frame draws them. */
private fun drawnOrder(doc: AnimDoc): List<Element> = doc.drawOrder().filter { it.kind.draws && doc.shown(it) }

/** What the debugger draws up to for [el]: itself when it draws, else (a container) the last drawn element inside it. */
private fun upToFor(doc: AnimDoc, el: Element?, order: List<Element>): String? {
    el ?: return null
    if (el.kind.draws) return el.id.takeIf { id -> order.any { it.id == id } }
    return order.lastOrNull { doc.isInside(it.id, el.id) }?.id
}

/**
 * Layers › Debug, the frame debugger. Frame: the frame drawn up to an element or effect, with times ([DrawnUpTo]);
 * Path, Order and Steps: how it is put together ([FrameTrace]); Links: what takes something from what. The gear: which
 * infos and buttons the lists show. [onJump] opens an element or effect in its own menu.
 */
@Composable
internal fun FrameDebugMenu(ui: EditorUi, vm: EditorViewModel, index: State<Int>, onJump: (DebugJump) -> Unit) {
    val view by vm.debugView.collectAsState()
    val prefs by vm.appPrefs.settings.collectAsState()
    val look = remember(prefs.debugHidden) { DebugLook(prefs.debugHidden) }
    var settings by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        com.subspace.stickerlab.ui.common.SubNavbar(DebugView.entries.map { it.label }, view, Modifier.weight(1f)) { vm.pickDebugStep(null); vm.debugView.value = it }
        MiniButton(Icons.Filled.Tune, "What the lists show", tint = if (settings) MaterialTheme.colorScheme.primary else Color.Unspecified) { settings = !settings }
    }
    if (settings) DebugSettings(look, vm)
    val shown = DebugView.entries[view]
    if (shown == DebugView.FRAME) { DrawnUpTo(ui, vm, index, look, onJump); return }
    val step by vm.debugStep.collectAsState()
    LaunchedEffect(ui.doc, index.value, step, ui.cameraView) {
        kotlinx.coroutines.delay(120)
        vm.runFrameTrace(step)
    }
    if (shown == DebugView.LINKS) { DebugLinks(ui.doc, look, vm, onJump); return }
    val trace = vm.frameTrace.collectAsState().value
    if (trace == null) { Hint("Drawing the frame…"); return }
    when (shown) {
        DebugView.PATH -> DebugPath(ui.doc, trace, look, vm, onJump)
        DebugView.ORDER -> DebugOrder(ui.doc, trace, look, vm, onJump)
        else -> DebugSteps(ui.doc, trace, look, vm, onJump)
    }
}

/**
 * The frame shown drawn up to the selected element (it and
 * everything below it; none selected or Whole frame = all, with the camera's effects), and the
 * hierarchy with roughly how long each element took to draw (on the CPU, nothing kept, so
 * every element's own cost; containers: what is inside them). Up / Down step the selection
 * through the drawing order to watch the frame build up.
 */
@Composable
private fun DrawnUpTo(ui: EditorUi, vm: EditorViewModel, index: State<Int>, look: DebugLook, onJump: (DebugJump) -> Unit) {
    val doc = ui.doc
    val c = MaterialTheme.colorScheme
    val order = remember(doc) { drawnOrder(doc) }
    var whole by remember { mutableStateOf(false) }
    // an effect picked (of the selected element): drawn up to it, the element's later effects left out
    var fxPick by remember { mutableStateOf<String?>(null) }
    val upTo = if (whole) null else upToFor(doc, ui.selected, order)
    val upToFx = fxPick?.takeIf { f -> upTo != null && doc.element(upTo)?.mods?.any { it.id == f && it.on } == true }
    val dbg by vm.frameDebug.collectAsState()
    // drawn again when the frame, the scene, the camera view, the element or the effect changes
    LaunchedEffect(doc, index.value, upTo, upToFx, ui.cameraView) {
        kotlinx.coroutines.delay(120)
        vm.runFrameDebug(upTo, upToFx)
    }
    // the steps Up / Down go through: each element's effects one by one, then the whole element
    val steps = remember(order) { order.flatMap { el -> el.mods.filter { it.on }.map { el.id to it.id } + (el.id to null) } }
    val pos = upTo?.let { id -> steps.indexOf(id to upToFx).takeIf { it >= 0 } ?: steps.indexOf(id to null) } ?: -1
    val goTo: (Pair<String, String?>) -> Unit = { (id, f) -> whole = false; fxPick = f; vm.select(id) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        // up = toward the front (drawn later), down = toward the back
        MiniButton(Icons.Filled.ArrowUpward, "Next step drawn (an effect, or the element)") {
            steps.getOrNull(if (pos < 0) 0 else (pos + 1).coerceAtMost(steps.lastIndex))?.let(goTo)
        }
        MiniButton(Icons.Filled.ArrowDownward, "Step drawn before") {
            steps.getOrNull(if (pos < 0) steps.lastIndex else (pos - 1).coerceAtLeast(0))?.let(goTo)
        }
        FilterChip(whole || upTo == null, { whole = !whole }, label = { Text("Whole frame", fontSize = 11.sp) }, modifier = Modifier.height(30.dp).toggleMark(whole || upTo == null))
        Spacer(Modifier.weight(1f))
        MiniButton(Icons.Filled.Refresh, "Draw again") { vm.runFrameDebug(upTo, upToFx) }
    }
    val elName = upTo?.let { id -> doc.element(id)?.let { it.name.ifBlank { it.kind.label } } }
    val fxName = upToFx?.let { f -> doc.element(upTo)?.mods?.firstOrNull { it.id == f }?.let { com.subspace.stickerlab.data.EffectSpecs.spec(it.type).label } }
    val name = elName?.let { if (fxName != null) "$it › $fxName" else it }
    Text(
        (if (name != null) "Drawn up to: $name (${pos + 1} of ${steps.size})" else "Whole frame (${order.size} elements" + if (ui.cameraView) ", camera effects)" else ")") +
            (dbg?.let { " · %.1f ms".format(it.totalNs / 1e6) } ?: ""),
        fontSize = 11.sp, color = c.primary, modifier = Modifier.padding(start = 4.dp, top = 2.dp),
    )
    // the frame as far as it is drawn shows in the preview above
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        // the hierarchy with each element's time
        val times = dbg?.times.orEmpty()
        // bars: shares of the slowest element (effects as "element/effect" keys are part of it)
        val most = (times.filterKeys { '/' !in it }.values.maxOrNull() ?: 1L).coerceAtLeast(1L)
        val rows = remember(doc) { tree(doc, bones = false) }
        Column(Modifier.weight(1f)) {
            rows.forEach { r ->
                val el = r.el
                val own = times[el.id]
                // a container: what is inside it
                val ns = own ?: if (!el.kind.draws) times.entries.filter { doc.isInside(it.key, el.id) }.sumOf { it.value }.takeIf { it > 0 } else null
                val drawnNow = own != null
                val sel = ui.selected?.id == el.id
                Row(
                    Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(4.dp))
                        .background(if (sel) c.secondaryContainer else Color.Transparent)
                        .clickable { whole = false; fxPick = null; vm.select(el.id) }
                        .padding(start = (2 + r.depth * 8).dp, end = 2.dp)
                        .alpha(if (drawnNow || !el.kind.draws) 1f else 0.4f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(kindIcon(el.kind, !el.collapsed), null, Modifier.size(12.dp), tint = c.onSurfaceVariant)
                    Spacer(Modifier.width(3.dp))
                    Text(
                        el.name.ifBlank { el.kind.label }, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f),
                    )
                    if (el.kind.draws) BlendText(look, el.blend.label, doc.opacityOf(el))
                    if (!look.has(DebugInfo.TIME)) Unit else if (ns != null) {
                        // a bar: its share of the slowest element
                        Box(Modifier.width(36.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.surfaceVariant)) {
                            Box(
                                Modifier.fillMaxHeight().fillMaxWidth((ns.toFloat() / most).coerceIn(0.02f, 1f)).clip(RoundedCornerShape(3.dp))
                                    .background(if (ns > most * 0.6f) c.error else c.primary),
                            )
                        }
                        Text("%.1f".format(ns / 1e6), fontSize = 9.sp, color = c.onSurfaceVariant, modifier = Modifier.width(30.dp).padding(start = 3.dp))
                    } else Spacer(Modifier.width(66.dp))
                    if (sel) RowButtons(look, doc, vm, DebugJump(el.id), onJump)
                }
                // its effects (the ones on), each with its own time; picked: drawn up to it
                if (el.kind.draws) el.mods.filter { it.on }.forEach { m ->
                    val fns = times["${el.id}/${m.id}"]
                    val fsel = sel && upToFx == m.id
                    Row(
                        Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(4.dp))
                            .background(if (fsel) c.tertiaryContainer else Color.Transparent)
                            .clickable { goTo(el.id to m.id) }
                            .padding(start = (2 + (r.depth + 1) * 8).dp, end = 2.dp)
                            .alpha(if (fns != null) 1f else 0.4f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.AutoAwesome, null, Modifier.size(10.dp), tint = c.tertiary)
                        Spacer(Modifier.width(3.dp))
                        Text(
                            com.subspace.stickerlab.data.EffectSpecs.spec(m.type).label, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            fontWeight = if (fsel) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f),
                        )
                        BlendText(look, m.blend.label, m.opacity)
                        if (!look.has(DebugInfo.TIME)) Unit else if (fns != null) {
                            Box(Modifier.width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.surfaceVariant)) {
                                Box(
                                    Modifier.fillMaxHeight().fillMaxWidth((fns.toFloat() / most).coerceIn(0.02f, 1f)).clip(RoundedCornerShape(2.dp))
                                        .background(if (fns > most * 0.6f) c.error else c.tertiary),
                                )
                            }
                            Text("%.1f".format(fns / 1e6), fontSize = 9.sp, color = c.onSurfaceVariant, modifier = Modifier.width(30.dp).padding(start = 3.dp))
                        } else Spacer(Modifier.width(66.dp))
                        if (fsel) RowButtons(look, doc, vm, DebugJump(el.id, m.id), onJump)
                    }
                }
            }
        }
    }
    Hint(
        "The preview shows the frame drawn up to the selected element: it and everything behind it. Pick one of its effects to see it drawn up to that " +
            "effect (the later ones left out). Times are rough (ms on the CPU, nothing kept, one element at a time; an element's time " +
            "includes its effects); faded rows are not drawn yet. Up / Down step through every effect and element in drawing order.",
    )
}
