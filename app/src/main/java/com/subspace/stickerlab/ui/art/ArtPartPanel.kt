package com.subspace.stickerlab.ui.art

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Polyline
import androidx.compose.material.icons.filled.Tonality
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.art.ArtBlend
import com.subspace.stickerlab.art.ArtCap
import com.subspace.stickerlab.art.ArtFill
import com.subspace.stickerlab.art.ArtJoin
import com.subspace.stickerlab.art.ArtKind
import com.subspace.stickerlab.art.ArtNode
import com.subspace.stickerlab.art.ArtOp
import com.subspace.stickerlab.art.ArtPaint
import com.subspace.stickerlab.art.ArtPaintKind
import com.subspace.stickerlab.art.ArtShapes
import com.subspace.stickerlab.art.ArtStyle
import com.subspace.stickerlab.art.ArtTree
import com.subspace.stickerlab.ui.common.BlendButton
import com.subspace.stickerlab.ui.common.BlendMenu
import com.subspace.stickerlab.ui.common.ColorRow
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.SectionBox
import com.subspace.stickerlab.ui.editor.Hint
import com.subspace.stickerlab.ui.editor.MiniButton
import com.subspace.stickerlab.ui.editor.PATTERN_COLORS
import com.subspace.stickerlab.ui.editor.ParamControl

/* The Part tab (what the picked part is and where it sits) and the Style tab (its colors and line). */

@Composable
internal fun ColumnScope.ArtPartPanel(ui: ArtUi, studio: ArtStudio, ask: AskColor) {
    val n = ArtTree.find(ui.doc, ui.selected) ?: return Hint("Nothing is picked. Add a shape or a layer with + in the hierarchy.")
    fun live(f: (ArtNode) -> ArtNode) = studio.editNode(n.id, live = true, f)
    fun set(f: (ArtNode) -> ArtNode) = studio.editNode(n.id, f = f)
    @Composable
    fun slide(label: String, v: Float, range: ClosedFloatingPointRange<Float>, def: Float, text: (Float) -> String, change: (ArtNode, Float) -> ArtNode) =
        CompactSlider(label, v, range, def, { x -> live { change(it, x) } }, studio::commit, valueText = text)

    var rename by remember { mutableStateOf(false) }
    var blend by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(n.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
        MiniButton(Icons.Filled.Edit, "Rename") { rename = true }
        Box {
            BlendButton(n.blend.label, MaterialTheme.colorScheme.primary) { blend = true }
            BlendMenu(blend, { blend = false }, ArtBlend.entries.map { it.label }, n.blend.ordinal, "Blend") { i -> blend = false; set { it.copy(blend = ArtBlend.entries[i]) } }
        }
    }
    if (rename) RenameDialog(n.title, { rename = false }) { name -> set { it.copy(name = name) } }
    slide("Opacity", n.opacity, 0f..1f, 1f, ::percent) { x, v -> x.copy(opacity = v) }
    PillRow {
        ActionPill("Clip to the part below", selected = n.clip) { set { it.copy(clip = !it.clip) } }
        if (n.kind == ArtKind.PIXELS) ActionPill("Lock transparency", selected = n.alphaLock) { set { it.copy(alphaLock = !it.alphaLock) } }
        ActionPill("Locked", selected = n.locked) { set { it.copy(locked = !it.locked) } }
    }
    // what its outline does in a combined group
    if (ArtTree.parent(ui.doc, n.id)?.combine == true) PickRow("In the combined shape", ArtOp.entries.toList(), n.op, { it.label }) { v -> set { it.copy(op = v) } }

    val shape = n.shape
    if (n.kind == ArtKind.SHAPE && shape != null) SectionBox("art/part/shape", shape.kind.label) {
        ArtShapes.params(shape.kind).forEach { spec ->
            if (spec.visible?.invoke { k -> ArtShapes.value(shape, k) } == false) return@forEach
            ParamControl(spec, ArtShapes.value(shape, spec.key), { v -> live { x -> x.copy(shape = x.shape?.let { it.copy(params = it.params + (spec.key to v)) }) } }, studio::commit, null)
        }
        val most = ui.doc.long * 1.5f
        slide("Width", shape.w, 2f..most, 400f, ::px) { x, v -> x.copy(shape = x.shape?.copy(w = v)) }
        slide("Height", shape.h, 2f..most, 400f, ::px) { x, v -> x.copy(shape = x.shape?.copy(h = v)) }
    }
    if (n.kind == ArtKind.SHAPE && shape != null) SectionBox("art/part/kind", "Another shape", defaultOpen = false) {
        ShapeTiles(shape.kind) { k -> set { x -> x.copy(name = if (x.name.startsWith(shape.kind.label)) "" else x.name, shape = x.shape?.copy(kind = k)) } }
    }
    if (n.kind == ArtKind.PATH) SectionBox("art/part/path", "Path") {
        if (ui.tool != ArtTool.POINTS) PillRow { ActionPill("Edit its points", Icons.Filled.Polyline) { studio.setTool(ArtTool.POINTS) } } else PointTools(ui, studio)
        CompactToggle("Overlaps are holes", n.path?.evenOdd == true) { v -> set { it.copy(path = it.path?.copy(evenOdd = v)) } }
    }
    if (n.isGroup) SectionBox("art/part/group", "Group") {
        CompactToggle("One shape out of its shapes", n.combine) { v ->
            set { x -> x.copy(combine = v, style = if (v && !x.combine) x.children.firstOrNull { it.styled }?.style ?: x.style else x.style) }
        }
        Hint("Its shapes and paths become one outline with one style; each of them can add, cut out or overlap (pick it, then Part).")
    }
    if (n.kind == ArtKind.PIXELS) PixelAdjust(ui, studio)

    SectionBox("art/part/place", "Place") {
        val w = ui.doc.w.toFloat(); val h = ui.doc.h.toFloat()
        val p = n.place
        slide("X", p.x, (ui.doc.x - w / 2)..(ui.doc.x + w * 1.5f), 0f, ::px) { x, v -> x.copy(place = x.place.copy(x = v)) }
        slide("Y", p.y, (ui.doc.y - h / 2)..(ui.doc.y + h * 1.5f), 0f, ::px) { x, v -> x.copy(place = x.place.copy(y = v)) }
        slide("Turn", p.rotation, -180f..180f, 0f, { "${Math.round(it)}°" }) { x, v -> x.copy(place = x.place.copy(rotation = v)) }
        slide("Stretch ↔", p.scaleX, -3f..3f, 1f, { "×%.2f".format(it) }) { x, v -> x.copy(place = x.place.copy(scaleX = whole(v))) }
        slide("Stretch ↕", p.scaleY, -3f..3f, 1f, { "×%.2f".format(it) }) { x, v -> x.copy(place = x.place.copy(scaleY = whole(v))) }
        PillRow {
            ActionPill("Center") { studio.centerPart() }
            ActionPill("Flip ↔") { studio.flip(true) }
            ActionPill("Flip ↕") { studio.flip(false) }
        }
    }
    SectionBox("art/part/mask", "Mask") {
        val m = n.mask
        if (m == null) {
            PillRow { ActionPill(if (ui.area != null) "Mask from the selected area" else "Add a mask", Icons.Filled.Tonality) { studio.addMask() } }
            Hint("A mask hides pieces of the part without deleting them. The eraser hides, the brush shows again.")
        } else {
            CompactToggle("Paint on the mask", ui.onMask) { v -> studio.paintMask(v) }
            CompactToggle("On", m.on) { v -> set { it.copy(mask = it.mask?.copy(on = v)) } }
            CompactToggle("Inverted", m.invert) { v -> set { it.copy(mask = it.mask?.copy(invert = v)) } }
            PillRow { ActionPill("Remove the mask", danger = true) { studio.removeMask() } }
        }
    }
    SectionBox("art/part/convert", "Convert") {
        PillRow {
            if (n.kind == ArtKind.SHAPE || (n.isGroup && n.combine)) ActionPill("To a path", Icons.Filled.Polyline) { studio.toPath() }
            if (n.kind != ArtKind.PIXELS) ActionPill("To pixels", Icons.Filled.GridOn) { studio.toPixels(withFx = false) }
            if (n.activeFx.isNotEmpty()) ActionPill("Paint the effects in", Icons.Filled.GridOn) { studio.toPixels(withFx = true) }
        }
        Hint("Pixels can be painted on, but lose the settings of the shape. Undo brings them back.")
    }
}

private fun px(v: Float) = "%.0f px".format(v)
/** (A part of no size could never be stretched again.) */
private fun whole(v: Float) = if (kotlin.math.abs(v) < 0.02f) 0.02f else v

/** Changes to a pixel layer's colors, painted in when applied (inside the selected area, if there is one). */
@Composable
private fun PixelAdjust(ui: ArtUi, studio: ArtStudio) = SectionBox("art/part/adjust", "Change its pixels", defaultOpen = false) {
    var hue by remember { mutableFloatStateOf(0f) }
    var sat by remember { mutableFloatStateOf(0f) }
    var bright by remember { mutableFloatStateOf(0f) }
    var soft by remember { mutableFloatStateOf(6f) }
    val signed = { v: Float -> "%+.0f%%".format(v * 100) }
    CompactSlider("Hue", hue, -180f..180f, 0f, { hue = it }, {}, valueText = { "%+.0f°".format(it) })
    CompactSlider("Saturation", sat, -1f..1f, 0f, { sat = it }, {}, valueText = signed)
    CompactSlider("Brightness", bright, -1f..1f, 0f, { bright = it }, {}, valueText = signed)
    PillRow {
        ActionPill("Apply", enabled = hue != 0f || sat != 0f || bright != 0f) {
            val (a, b, c) = Triple(hue, sat, bright)
            studio.paintOnce { p, area, _ -> ArtFill.hsv(p, a, b, c, area) }
            hue = 0f; sat = 0f; bright = 0f
        }
        ActionPill("Invert") { studio.paintOnce { p, area, _ -> ArtFill.invert(p, area) } }
        ActionPill("Color 2 → color 1") { studio.paintOnce { p, area, _ -> ArtFill.replaceColor(p, ui.color2, ui.color, ui.tolerance, area) } }
        ActionPill("Clear", danger = true) { studio.clearPixels() }
    }
    CompactSlider("Blur by", soft, 1f..60f, 6f, { soft = it }, {}, valueText = ::px)
    PillRow { ActionPill("Blur") { val r = soft; studio.paintOnce { p, area, _ -> ArtFill.blur(p, r, area) } } }
}

@Composable
private fun RenameDialog(now: String, onDismiss: () -> Unit, onName: (String) -> Unit) {
    var text by remember { mutableStateOf(now) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Name of the part") },
        text = { OutlinedTextField(text, { text = it }, singleLine = true, keyboardOptions = com.subspace.stickerlab.ui.common.submitOptions(), keyboardActions = com.subspace.stickerlab.ui.common.submitActions({ onName(text.trim()); onDismiss() })) },
        confirmButton = { TextButton({ onName(text.trim()); onDismiss() }) { Text("OK") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

/** Fill and line of the picked shape, path or combined group; with none picked: of the next one drawn. */
@Composable
internal fun ColumnScope.ArtStylePanel(ui: ArtUi, studio: ArtStudio, ask: AskColor) {
    val n = ArtTree.find(ui.doc, ui.selected)?.takeIf { it.styled }
    val s = n?.style ?: ui.style
    // what is picked for one part is also the look of the next
    fun set(live: Boolean, f: (ArtStyle) -> ArtStyle) {
        studio.set { it.copy(style = f(it.style.takeIf { n == null } ?: s)) }
        if (n != null) studio.editNode(n.id, live) { it.copy(style = f(it.style)) }
    }
    if (n == null) Hint("Look of the next shape or path. Pick one to change it.")
    @Composable
    fun paint(key: String, name: String, p: ArtPaint, change: (ArtStyle, ArtPaint) -> ArtStyle) {
        PickRow(null, ArtPaintKind.entries.toList(), p.kind, { it.label }) { k -> set(false) { change(it, p.copy(kind = k)) } }
        if (p.kind == ArtPaintKind.NONE) return
        ColorRow(if (p.kind == ArtPaintKind.SOLID) "Color" else "From", p.color, PATTERN_COLORS, { v -> set(false) { change(it, p.copy(color = v)) } }, {
            ask("$name color", p.color) { c, done -> set(!done) { st -> change(st, now(st, key).copy(color = c)) } }
        })
        if (p.kind != ArtPaintKind.SOLID) ColorRow("To", p.color2, PATTERN_COLORS, { v -> set(false) { change(it, p.copy(color2 = v)) } }, {
            ask("$name color 2", p.color2) { c, done -> set(!done) { st -> change(st, now(st, key).copy(color2 = c)) } }
        })
        if (p.kind == ArtPaintKind.LINEAR || p.kind == ArtPaintKind.SWEEP) CompactSlider(
            "Direction", p.angle, 0f..360f, 90f, { v -> set(true) { change(it, p.copy(angle = v)) } }, studio::commit, valueText = { "%.0f°".format(it) },
        )
    }
    SectionBox("art/style/fill", "Fill") { paint("fill", "Fill", s.fill) { st, p -> st.copy(fill = p) } }
    SectionBox("art/style/line", "Line") {
        paint("line", "Line", s.line) { st, p -> st.copy(line = p) }
        if (s.line.kind != ArtPaintKind.NONE) {
            CompactSlider("Width", s.width, 0.5f..200f, 16f, { v -> set(true) { it.copy(width = v) } }, studio::commit, valueText = { "%.1f px".format(it) })
            CompactToggle("Behind the fill", s.lineBehind) { v -> set(false) { it.copy(lineBehind = v) } }
            PickRow("Ends", ArtCap.entries.toList(), s.cap, { it.label }) { v -> set(false) { it.copy(cap = v) } }
            PickRow("Corners", ArtJoin.entries.toList(), s.join, { it.label }) { v -> set(false) { it.copy(join = v) } }
            CompactSlider("Dashes", s.dash, 0f..10f, 0f, { v -> set(true) { it.copy(dash = v) } }, studio::commit, valueText = { if (it <= 0f) "off" else "%.1f".format(it) })
            if (s.dash > 0f) CompactSlider("Gaps", s.gap, 0.1f..10f, 2f, { v -> set(true) { it.copy(gap = v) } }, studio::commit)
        }
    }
}

private fun now(s: ArtStyle, key: String) = if (key == "fill") s.fill else s.line
