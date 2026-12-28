package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.LensSpecs
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.SceneDepth
import com.subspace.stickerlab.ui.common.LocalPropHost
import kotlin.math.abs

/** A color per row of the hierarchy (golden angle around the hue circle: neighbors always differ). */
internal fun rowColor(i: Int): Color = Color.hsv((i * 137.508f) % 360f, 0.62f, 0.95f)

/** Width of the depth gutter on the left of each row. */
private val GUTTER = 128.dp

/**
 * Layers › Depth: the scene's depth for the camera's field of view. Every element has a line in
 * its own color in the gutter on the left: left = near, right = far, at its depth (its place in
 * the drawing order + its own depth and its parents'); the thin bar under it shows how far its own
 * depth moves it from its place. Drag a line sideways (or tap the gutter) to set the element's
 * depth. Above: field of view, the spacing between layers and the focus depth.
 */
@Composable
fun DepthMenu(ui: EditorUi, vm: EditorViewModel) {
    val doc = ui.doc
    val cam = doc.camera
    val fov = if (cam.visible) cam.lensValue("fov") else 0f
    if (fov <= 0f) {
        Hint(
            "Depth works through the camera's field of view (fake perspective): far elements look smaller and move " +
                "less when the camera moves. It is off now.",
        )
        FilledTonalButton(
            onClick = {
                vm.edit { d -> d.updateElement(AnimDoc.CAMERA_ID) { it.copy(visible = true, lens = it.lens + ("fov" to 0.5f)) } }
                vm.setCameraView(true)
            },
            modifier = Modifier.height(34.dp),
        ) { Text("Turn on depth (field of view)", fontSize = 12.sp) }
    }
    listOf("fov", "spread", "focus").forEach { key ->
        val spec = LensSpecs.param(key) ?: return@forEach
        if (key != "fov" && fov <= 0f) return@forEach
        if (key == "fov" && fov > 0f) DepthModeControls(doc, vm)
        LensControl(spec, doc, vm)
    }
    val sel = ui.selected?.takeIf { it.kind != ElementKind.CAMERA && !it.kind.folderLike }
    if (sel != null && fov > 0f) {
        val path = Props.transform(sel.id, "depth")
        ParamControl(
            LensSpecs.DEPTH.copy(label = "Depth: " + sel.name.ifBlank { sel.kind.label }),
            Props.number(doc, path) ?: 0f, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path,
            // in the color its line has below
            tint = tree(doc, bones = false).indexOfFirst { it.el.id == sel.id }.takeIf { it >= 0 }?.let(::rowColor),
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(
            ui.cameraView, { vm.setCameraView(!ui.cameraView) },
            label = { Text(if (ui.cameraView) "Camera view" else "View", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Filled.Videocam, null, Modifier.size(14.dp)) },
            modifier = Modifier.height(28.dp),
        )
        val planes = vm.appPrefs.settings.collectAsState().value.depthPlanes
        FilterChip(
            planes, { vm.appPrefs.update { it.copy(depthPlanes = !planes) } },
            label = { Text("Planes", fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Filled.Layers, null, Modifier.size(14.dp)) },
            modifier = Modifier.height(28.dp),
        )
        Spacer(Modifier.weight(1f))
        if (doc.elements.any { it.transform.depth != 0f }) TextButton(onClick = {
            vm.edit { d -> d.copy(elements = d.elements.map { it.copy(transform = it.transform.copy(depth = 0f)) }) }
            vm.showMessage("Own depths reset: every element at its place in the layer order")
        }) { Text("Reset own depths", fontSize = 12.sp) }
    }

    val depths = remember(doc) { SceneDepth.all(doc) }
    val rows = remember(doc) { tree(doc, bones = false) }
    val focus = remember(doc) { SceneDepth.zero(doc) }
    val range = remember(doc) { depthRange(doc) }
    val c = MaterialTheme.colorScheme
    // the axis' labels over the gutter
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.width(GUTTER)) {
            Text("near −%.1f".format(range), fontSize = 9.sp, color = c.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text("far +%.1f".format(range), fontSize = 9.sp, color = c.onSurfaceVariant)
        }
        Text(
            "  drag a line: depth", fontSize = 9.sp, color = c.onSurfaceVariant, maxLines = 1,
            modifier = Modifier.weight(1f),
        )
    }
    rows.forEachIndexed { i, r ->
        DepthRow(r, i, depths[r.el.id] ?: 0f, range, focus, fov > 0f, ui, vm)
    }
    if (rows.isEmpty()) Hint("No elements yet.")
}

@Composable
private fun DepthRow(r: TreeRow, index: Int, depth: Float, range: Float, focus: Float, active: Boolean, ui: EditorUi, vm: EditorViewModel) {
    val el = r.el
    val doc = ui.doc
    val c = MaterialTheme.colorScheme
    val color = rowColor(index)
    val selected = ui.selected?.id == el.id
    // panels are placed too: at the very back (plus their own depth)
    val placed = el.kind.draws && doc.shown(el)
    // the depth from its place alone (what its own depth adds to)
    val ownTotal = SceneDepth.own(doc, el)
    val layer = depth - ownTotal
    val path = Props.transform(el.id, "depth")
    val host = LocalPropHost.current
    val limits = host?.range(path) ?: LensSpecs.DEPTH.let { it.min..it.max }
    val rangeNow by rememberUpdatedState(range)
    val limitsNow by rememberUpdatedState(limits)
    val editable = el.kind != ElementKind.CAMERA
    fun setOwn(f: (Float) -> Float, live: Boolean) {
        vm.update { d -> d.updateElement(el.id) { e -> e.copy(transform = e.transform.copy(depth = f(e.transform.depth).coerceIn(limitsNow.start, limitsNow.endInclusive))) } }
        if (!live) vm.commit()
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 1.dp).height(30.dp).clip(RoundedCornerShape(6.dp))
            .background(if (selected) c.secondaryContainer else Color.Transparent)
            .alpha(if (doc.shown(el)) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // the gutter: the axis, the focus, and this element's line at its depth
        Canvas(
            Modifier.width(GUTTER).fillMaxHeight().background(c.surfaceVariant.copy(alpha = 0.35f))
                .then(
                    if (!editable) Modifier else Modifier
                        .pointerInput(el.id) {
                            detectTapGestures { o ->
                                vm.select(el.id)
                                val target = (o.x / size.width * 2f - 1f) * rangeNow
                                setOwn({ own -> own + (target - currentDepth(vm, el.id)) }, live = false)
                            }
                        }
                        .pointerInput(el.id) {
                            detectHorizontalDragGestures(
                                onDragStart = { vm.select(el.id) },
                                onDragEnd = { vm.commit() },
                                onDragCancel = { vm.commit() },
                            ) { ch, dx ->
                                ch.consume()
                                val dd = dx / size.width * 2f * rangeNow
                                setOwn({ it + dd }, live = true)
                            }
                        },
                ),
        ) {
            fun x(d: Float) = ((d / range + 1f) / 2f).coerceIn(0f, 1f) * size.width
            val h = size.height
            // 0 and the focus depth
            drawLine(c.outlineVariant, Offset(x(0f), 0f), Offset(x(0f), h), 1.dp.toPx())
            if (active) drawLine(
                c.primary.copy(alpha = 0.6f), Offset(x(focus), 0f), Offset(x(focus), h), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
            )
            // how far its own depth moves it from its place in the order
            if (placed && abs(ownTotal) > 1e-4f) drawLine(color.copy(alpha = 0.5f), Offset(x(layer), h / 2), Offset(x(depth), h / 2), 2.dp.toPx())
            val px = x(depth)
            val w = if (selected) 4.dp.toPx() else 3.dp.toPx()
            if (placed) drawLine(color, Offset(px, 2.dp.toPx()), Offset(px, h - 2.dp.toPx()), w)
            else drawLine(
                color, Offset(px, 2.dp.toPx()), Offset(px, h - 2.dp.toPx()), w * 0.7f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
            )
            drawCircle(color, if (selected) 5.dp.toPx() else 3.5.dp.toPx(), Offset(px, h / 2))
        }
        Row(
            Modifier.weight(1f).fillMaxHeight().clickable { vm.select(el.id) }.padding(start = (4 + r.depth * 10).dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
            Spacer(Modifier.width(4.dp))
            Icon(kindIcon(el.kind, open = !el.collapsed), null, Modifier.size(13.dp), tint = c.onSurfaceVariant)
            Spacer(Modifier.width(3.dp))
            Text(
                el.name.ifBlank { el.kind.label }, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f),
            )
            Text(
                "%+.2f".format(depth) + if (abs(el.transform.depth) > 1e-4f) " (%+.2f)".format(el.transform.depth) else "",
                fontSize = 10.sp, color = if (placed) c.onSurfaceVariant else c.outline, maxLines = 1,
            )
        }
    }
}

/** [id]'s depth in the editor's document now (not as composed: it may have changed during a gesture). */
private fun currentDepth(vm: EditorViewModel, id: String): Float = SceneDepth.all(vm.ui.value.doc)[id] ?: 0f
