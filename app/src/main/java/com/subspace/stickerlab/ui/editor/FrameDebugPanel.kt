package com.subspace.stickerlab.ui.editor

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
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Refresh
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
 * Layers › Debug, the frame debugger: the frame shown drawn up to the selected element (it and
 * everything below it; none selected or Whole frame = all, with the camera's effects), and the
 * hierarchy with roughly how long each element took to draw (on the CPU, nothing kept, so
 * every element's own cost; containers: what is inside them). Up / Down step the selection
 * through the drawing order to watch the frame build up.
 */
@Composable
fun FrameDebugPanel(ui: EditorUi, vm: EditorViewModel, index: State<Int>) {
    val doc = ui.doc
    val c = MaterialTheme.colorScheme
    val order = remember(doc) { drawnOrder(doc) }
    var whole by remember { mutableStateOf(false) }
    val upTo = if (whole) null else upToFor(doc, ui.selected, order)
    val dbg by vm.frameDebug.collectAsState()
    // drawn again when the frame, the scene, the camera view or the element changes
    LaunchedEffect(doc, index.value, upTo, ui.cameraView) {
        kotlinx.coroutines.delay(120)
        vm.runFrameDebug(upTo)
    }
    val pos = upTo?.let { id -> order.indexOfFirst { it.id == id } } ?: -1
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        // up = toward the front (drawn later), down = toward the back
        MiniButton(Icons.Filled.ArrowUpward, "Next element drawn (to the front)") {
            whole = false
            val next = order.getOrNull(if (pos < 0) 0 else (pos + 1).coerceAtMost(order.lastIndex))
            next?.let { vm.select(it.id) }
        }
        MiniButton(Icons.Filled.ArrowDownward, "Element drawn before (to the back)") {
            whole = false
            val prev = order.getOrNull(if (pos < 0) order.lastIndex else (pos - 1).coerceAtLeast(0))
            prev?.let { vm.select(it.id) }
        }
        FilterChip(whole || upTo == null, { whole = !whole }, label = { Text("Whole frame", fontSize = 11.sp) }, modifier = Modifier.height(30.dp))
        Spacer(Modifier.weight(1f))
        MiniButton(Icons.Filled.Refresh, "Draw again") { vm.runFrameDebug(upTo) }
    }
    val name = upTo?.let { id -> doc.element(id)?.let { it.name.ifBlank { it.kind.label } } }
    Text(
        (if (name != null) "Drawn up to: $name (${pos + 1} of ${order.size})" else "Whole frame (${order.size} elements" + if (ui.cameraView) ", camera effects)" else ")") +
            (dbg?.let { " · %.1f ms".format(it.totalNs / 1e6) } ?: ""),
        fontSize = 11.sp, color = c.primary, modifier = Modifier.padding(start = 4.dp, top = 2.dp),
    )
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        // the frame as far as it is drawn
        Box(
            Modifier.width(132.dp).aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(Color(0xFF2E2E2E))
                .border(1.dp, c.outlineVariant, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            dbg?.let { d ->
                Image(d.image, "The frame drawn up to the selected element", Modifier.fillMaxWidth().aspectRatio(1f), contentScale = ContentScale.Fit)
            } ?: Text("…", color = Color.White)
        }
        Spacer(Modifier.width(8.dp))
        // the hierarchy with each element's time
        val times = dbg?.times.orEmpty()
        val most = (times.values.maxOrNull() ?: 1L).coerceAtLeast(1L)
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
                        .clickable { whole = false; vm.select(el.id) }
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
                    if (ns != null) {
                        // a bar: its share of the slowest element
                        Box(Modifier.width(36.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.surfaceVariant)) {
                            Box(
                                Modifier.fillMaxHeight().fillMaxWidth((ns.toFloat() / most).coerceIn(0.02f, 1f)).clip(RoundedCornerShape(3.dp))
                                    .background(if (ns > most * 0.6f) c.error else c.primary),
                            )
                        }
                        Text("%.1f".format(ns / 1e6), fontSize = 9.sp, color = c.onSurfaceVariant, modifier = Modifier.width(30.dp).padding(start = 3.dp))
                    } else Spacer(Modifier.width(66.dp))
                }
            }
        }
    }
    Hint(
        "The frame drawn up to the selected element: it and everything behind it. Times are rough (ms on the CPU, nothing kept, " +
            "one element at a time); faded rows are not drawn yet. Up / Down step through the drawing order.",
    )
}
