package com.subspace.stickerlab.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.art.ArtDoc
import com.subspace.stickerlab.art.ArtParallax
import com.subspace.stickerlab.art.ArtSway
import com.subspace.stickerlab.art.ArtTree
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.SectionBox
import com.subspace.stickerlab.ui.editor.Hint
import kotlin.math.roundToInt

/* The Depth tab (parallax) and the Canvas tab. */

@Composable
internal fun ColumnScope.ArtDepthPanel(ui: ArtUi, studio: ArtStudio) {
    val p = ui.doc.parallax
    fun set(live: Boolean, f: (ArtParallax) -> ArtParallax) = studio.edit(live) { it.copy(parallax = f(it.parallax)) }
    CompactToggle("Depth on", p.on) { v -> set(false) { it.copy(on = v) } }
    val n = ArtTree.find(ui.doc, ui.selected)
    if (n != null) CompactSlider(
        "Depth of ${n.title}", n.depth, -1f..1f, 0f, { v -> studio.editNode(n.id, live = true) { it.copy(depth = v) } }, studio::commit,
        valueText = { if (it == 0f) "level" else "%.2f %s".format(kotlin.math.abs(it), if (it > 0f) "far" else "near") },
    )
    if (n != null && n.isGroup && n.children.size > 1) PillRow {
        ActionPill("Spread its parts in depth") {
            studio.editNode(n.id) { g -> g.copy(children = g.children.mapIndexed { i, c -> c.copy(depth = 1f - 2f * i / (g.children.size - 1)) }) }
        }
    } else if (n == null || !n.isGroup) if (ui.doc.nodes.size > 1) PillRow {
        ActionPill("Spread all parts in depth") {
            studio.edit { d -> d.copy(nodes = d.nodes.mapIndexed { i, c -> c.copy(depth = 1f - 2f * i / (d.nodes.size - 1)) }) }
        }
    }
    if (!p.on) return
    SectionBox("art/depth/view", "View") {
        Box(Modifier.fillMaxWidth().padding(4.dp), contentAlignment = Alignment.Center) {
            ViewPad(p.viewX, p.viewY, { x, y -> set(true) { it.copy(viewX = x, viewY = y) } }, studio::commit)
        }
        CompactSlider("Strength", p.amount, 0f..0.5f, 0.12f, { v -> set(true) { it.copy(amount = v) } }, studio::commit, valueText = ::percent)
        CompactSlider("Far is smaller", p.zoom, 0f..0.6f, 0f, { v -> set(true) { it.copy(zoom = v) } }, studio::commit, valueText = ::percent)
        CompactSlider("Follows the scene's camera", p.camera, 0f..3f, 1f, { v -> set(true) { it.copy(camera = v) } }, studio::commit, valueText = { "×%.2f".format(it) })
    }
    SectionBox("art/depth/sway", "Movement") {
        PickRow(null, ArtSway.entries.toList(), p.sway, { it.label }) { v -> set(false) { it.copy(sway = v) } }
        if (p.sway != ArtSway.NONE) {
            CompactSlider("Size", p.swaySize, 0f..1f, 0.5f, { v -> set(true) { it.copy(swaySize = v) } }, studio::commit, valueText = ::percent)
            CompactSlider("Times per loop", p.cycles.toFloat(), 1f..8f, 1f, { v -> set(true) { it.copy(cycles = v.roundToInt().coerceAtLeast(1)) } }, studio::commit, valueText = { "%.0f".format(it) })
        }
    }
    Hint("Parts at different depths move against each other when the view, the movement or the scene's camera shifts. Press play on top to see the movement.")
}

/** Drag to look at the drawing from the side; it springs into the middle when close to it. */
@Composable
private fun ViewPad(x: Float, y: Float, onView: (Float, Float) -> Unit, onDone: () -> Unit) {
    val out by rememberUpdatedState(onView)
    val done by rememberUpdatedState(onDone)
    val line = MaterialTheme.colorScheme.outline
    val dot = MaterialTheme.colorScheme.primary
    val back = MaterialTheme.colorScheme.surfaceVariant
    Canvas(
        Modifier.size(120.dp).clip(RoundedCornerShape(14.dp)).pointerInput(Unit) {
            fun snap(v: Float) = v.coerceIn(-1f, 1f).let { if (kotlin.math.abs(it) < 0.08f) 0f else it }
            fun to(o: Offset) = out(snap(o.x / size.width * 2f - 1f), snap(o.y / size.height * 2f - 1f))
            awaitEachGesture {
                val d = awaitFirstDown()
                d.consume(); to(d.position)
                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                    c.consume()
                    if (!c.pressed) break
                    to(c.position)
                }
                done()
            }
        },
    ) {
        drawRect(back)
        drawLine(line, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 1.dp.toPx())
        drawLine(line, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx())
        drawCircle(dot, 9.dp.toPx(), Offset((x + 1f) / 2f * size.width, (y + 1f) / 2f * size.height))
    }
}

@Composable
internal fun ColumnScope.ArtCanvasPanel(ui: ArtUi, studio: ArtStudio, backing: ArtBacking, onBacking: (ArtBacking) -> Unit, toolsRight: Boolean, onToolsRight: (Boolean) -> Unit) {
    val d = ui.doc
    Text("${d.w} × ${d.h} px", fontSize = 12.sp, modifier = Modifier.padding(4.dp))
    PillRow {
        ActionPill("Crop to the drawing", Icons.Filled.Crop) { studio.cropCanvas() }
        ActionPill("More room") { studio.sizeCanvas((d.w * 1.25f).roundToInt(), (d.h * 1.25f).roundToInt()) }
        listOf(512, 1024, ArtDoc.MAX_SIZE).forEach { s -> ActionPill("$s²", selected = d.w == s && d.h == s) { studio.sizeCanvas(s, s) } }
    }
    PickRow("Shown on", ArtBacking.entries.toList(), backing, { it.label }, onBacking)
    PickRow("Tools", listOf(false, true), toolsRight, { if (it) "Right side" else "Left side" }, onToolsRight)
    Hint("The canvas is what the scene gets; the drawing keeps its size and place there when it changes. Two fingers move and zoom the view, a tap with two is undo, with three redo.")
}
