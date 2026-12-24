package com.subspace.stickerlab.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Tonality
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.art.ArtBlend
import com.subspace.stickerlab.art.ArtBrushMode
import com.subspace.stickerlab.art.ArtBrushes
import com.subspace.stickerlab.art.ArtGeometry
import com.subspace.stickerlab.art.ArtKind
import com.subspace.stickerlab.art.ArtMatrix
import com.subspace.stickerlab.art.ArtSelectOp
import com.subspace.stickerlab.art.ArtSelection
import com.subspace.stickerlab.art.ArtShape
import com.subspace.stickerlab.art.ArtShapeKind
import com.subspace.stickerlab.art.ArtShapes
import com.subspace.stickerlab.art.ArtTip
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.SectionBox
import com.subspace.stickerlab.ui.editor.Hint
import kotlin.math.min

/* The Tool tab: the settings of the tool in hand. */

@Composable
internal fun ColumnScope.ArtToolPanel(ui: ArtUi, studio: ArtStudio) {
    when (ui.tool) {
        ArtTool.MOVE -> {
            PillRow {
                ActionPill("Center") { studio.centerPart() }
                ActionPill("Center ↔") { studio.centerPart(y = false) }
                ActionPill("Center ↕") { studio.centerPart(x = false) }
                ActionPill("Flip ↔") { studio.flip(true) }
                ActionPill("Flip ↕") { studio.flip(false) }
            }
            Hint("Tap a part to pick it, drag to move it. The dots on its frame stretch it, the dot above turns it. A folded group is picked as a whole.")
        }
        ArtTool.POINTS -> PointTools(ui, studio)
        ArtTool.SHAPE -> {
            ShapeTiles(ui.shapeKind) { k -> studio.set { it.copy(shapeKind = k) } }
            PillRow { ActionPill("Add ${ui.shapeKind.label.lowercase()}", Icons.Filled.Add) { studio.addShape(ui.shapeKind) } }
            Hint("Drag on the canvas to draw it in any size, or tap for the usual one. Its settings are in Part, its colors in Style.")
        }
        ArtTool.PEN -> {
            if (ui.pen != null) PillRow { ActionPill("End the line", Icons.Filled.Check) { studio.endPen() } }
            Hint("Each tap adds a point; drag while adding it to bend the line. Tap the first point to close the shape. The next tap after that starts another path.")
        }
        ArtTool.LINE -> Hint("Draw freely: the line becomes a smooth path you can still edit. End where you began for a closed, filled shape.")
        ArtTool.BRUSH, ArtTool.ERASER, ArtTool.BLEND -> BrushSettings(ui, studio)
        ArtTool.FILL -> {
            AreaFinder(ui, studio)
            PillRow { ActionPill("Fill the whole layer", Icons.Filled.FormatColorFill) { studio.fillArea() } }
        }
        ArtTool.GRADIENT -> {
            PickRow("Form", listOf(false, true), ui.radial, { if (it) "Round" else "Straight" }) { v -> studio.set { it.copy(radial = v) } }
            Hint("Drag from where the first color starts to where the second one is reached. Only the selected area is painted, if there is one.")
        }
        ArtTool.SELECT -> SelectTools(ui, studio)
        ArtTool.PICK -> Hint("Tap or drag over the drawing to take its color.")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShapeTiles(picked: ArtShapeKind, onPick: (ArtShapeKind) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
    ArtShapeKind.entries.forEach { k ->
        val sel = k == picked
        val path = remember(k) { ArtShapes.outline(ArtShape(k, 100f, 100f * min(1f, 1f / ArtShapes.aspect(k).coerceAtLeast(0.1f)))) }
        Column(
            Modifier.clip(RoundedCornerShape(8.dp)).background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onPick(k) }.padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val ink = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            Canvas(Modifier.size(28.dp)) {
                val s = size.width / 108f
                drawPath(ArtGeometry.toAndroid(path, ArtMatrix.move(center.x, center.y) * ArtMatrix.scale(s, s)).asComposePath(), ink)
            }
            Text(k.label.substringAfter("Speech ").replaceFirstChar { it.uppercase() }, fontSize = 8.sp, lineHeight = 9.sp, maxLines = 1)
        }
    }
}

@Composable
internal fun PointTools(ui: ArtUi, studio: ArtStudio) {
    val n = studio.selected
    if (n?.kind != ArtKind.PATH) {
        if (n?.kind == ArtKind.SHAPE || (n?.isGroup == true && n.combine)) PillRow { ActionPill("Turn it into a path") { studio.toPath() } }
        Hint("Pick a path to move its points. A primitive has to be turned into a path first (it loses its own settings).")
        return
    }
    PillRow {
        ActionPill("Corner / smooth", enabled = ui.point != null) { studio.smoothPoint() }
        ActionPill("Delete point", Icons.Filled.Delete, enabled = ui.point != null, danger = true) { studio.removePoint() }
        ActionPill("Open / close") { studio.closePath() }
        ActionPill("Smooth all") { studio.smoothPath() }
        ActionPill("Fewer points") { studio.simplifyPath() }
    }
    Hint("Tap a point to pick it, drag it or its handles. A tap on the line adds a point.")
}

@Composable
private fun BrushSettings(ui: ArtUi, studio: ArtStudio) {
    val b = ui.brush ?: return
    val list = remember(ui.tool) {
        when (ui.tool) {
            ArtTool.BRUSH -> ArtBrushes.byMode(ArtBrushMode.PAINT)
            ArtTool.ERASER -> ArtBrushes.byMode(ArtBrushMode.ERASE)
            else -> ArtBrushes.presets.filter { it.mode != ArtBrushMode.PAINT && it.mode != ArtBrushMode.ERASE }
        }
    }
    PillRow { list.forEach { p -> ActionPill(p.name, selected = p.name == b.name) { studio.editBrush { p } } } }
    @Composable
    fun slide(label: String, v: Float, def: Float, range: ClosedFloatingPointRange<Float> = 0f..1f, text: (Float) -> String = ::percent, set: (com.subspace.stickerlab.art.ArtBrush, Float) -> com.subspace.stickerlab.art.ArtBrush) =
        CompactSlider(label, v, range, def, { x -> studio.editBrush { set(it, x) } }, {}, valueText = text)
    val p = list.firstOrNull { it.name == b.name } ?: list.first()
    slide("Size", sizeToSlide(b.size), sizeToSlide(p.size), text = { sizeText(slideToSize(it)) }) { x, v -> x.copy(size = slideToSize(v)) }
    if (ui.tool == ArtTool.BLEND) slide("Strength", b.strength, p.strength, 0.02f..1f) { x, v -> x.copy(strength = v) }
    else {
        slide("Opacity", b.opacity, p.opacity, 0.02f..1f) { x, v -> x.copy(opacity = v) }
        slide("Flow", b.flow, p.flow, 0.02f..1f) { x, v -> x.copy(flow = v) }
    }
    slide("Hardness", b.hardness, p.hardness) { x, v -> x.copy(hardness = v) }
    slide("Steady line", b.stabilize, p.stabilize) { x, v -> x.copy(stabilize = v) }
    if (ui.tool == ArtTool.BRUSH) {
        slide("Mix with the colors below", b.wetness, p.wetness) { x, v -> x.copy(wetness = v) }
        PickRow("Blend", listOf(ArtBlend.NORMAL, ArtBlend.MULTIPLY, ArtBlend.SCREEN, ArtBlend.OVERLAY, ArtBlend.ADD), b.blend, { it.label }) { v -> studio.editBrush { it.copy(blend = v) } }
    }
    SectionBox("art/brush/pen", "Pressure", defaultOpen = false) {
        slide("Light touch: thinner", b.pressureSize, p.pressureSize) { x, v -> x.copy(pressureSize = v) }
        slide("Light touch: paler", b.pressureOpacity, p.pressureOpacity) { x, v -> x.copy(pressureOpacity = v) }
        slide("Thin start", b.taper, p.taper) { x, v -> x.copy(taper = v) }
    }
    SectionBox("art/brush/tip", "Tip", defaultOpen = false) {
        PickRow(null, ArtTip.entries.toList(), b.tip, { it.label }) { v -> studio.editBrush { it.copy(tip = v) } }
        slide("Spacing", b.spacing, p.spacing, 0.01f..2f) { x, v -> x.copy(spacing = v) }
        slide("Flatness", b.roundness, p.roundness, 0.05f..1f) { x, v -> x.copy(roundness = v) }
        slide("Angle", b.angle, p.angle, -180f..180f, { "%.0f°".format(it) }) { x, v -> x.copy(angle = v) }
        CompactToggle("Turns with the line", b.angleFollows) { v -> studio.editBrush { it.copy(angleFollows = v) } }
        slide("Paper", b.grain, p.grain) { x, v -> x.copy(grain = v) }
        slide("Scatter", b.scatter, p.scatter, 0f..3f) { x, v -> x.copy(scatter = v) }
        slide("Random size", b.sizeJitter, p.sizeJitter) { x, v -> x.copy(sizeJitter = v) }
        slide("Random angle", b.angleJitter, p.angleJitter) { x, v -> x.copy(angleJitter = v) }
        CompactToggle("Soft edges", b.antialias) { v -> studio.editBrush { it.copy(antialias = v) } }
    }
}

/** How the bucket and the wand find an area. */
@Composable
private fun AreaFinder(ui: ArtUi, studio: ArtStudio) {
    PickRow("Look at", ArtLookAt.entries.toList(), ui.lookAt, { it.label }) { v -> studio.set { it.copy(lookAt = v) } }
    CompactSlider("Tolerance", ui.tolerance, 0f..1f, 0.15f, { v -> studio.set { it.copy(tolerance = v) } }, {}, valueText = ::percent)
    CompactSlider("Close gaps", ui.gapClose.toFloat(), 0f..20f, 0f, { v -> studio.set { it.copy(gapClose = Math.round(v)) } }, {}, valueText = { "%.0f px".format(it) })
}

@Composable
private fun SelectTools(ui: ArtUi, studio: ArtStudio) {
    PickRow(null, ArtSelectKind.entries.toList(), ui.areaKind, { it.label }) { v -> studio.set { it.copy(areaKind = v) } }
    PickRow("Together with the area there is", ArtSelectOp.entries.toList(), ui.areaOp, { it.label }) { v -> studio.set { it.copy(areaOp = v) } }
    if (ui.areaKind == ArtSelectKind.WAND) AreaFinder(ui, studio)
    val any = ui.area != null
    SectionBox("art/select/area", "Area") {
        PillRow {
            ActionPill("All") { studio.changeArea { ArtSelection.all(it.w, it.h) } }
            ActionPill("None", enabled = any) { studio.clearArea() }
            ActionPill("Invert", enabled = any) { studio.changeArea { it.inverted() } }
            ActionPill("What the part covers") { studio.areaOfPart() }
            ActionPill("Larger", enabled = any) { studio.changeArea { it.grown(4) } }
            ActionPill("Smaller", enabled = any) { studio.changeArea { it.grown(-4) } }
            ActionPill("Soften", enabled = any) { studio.changeArea { it.feathered(6f) } }
        }
    }
    SectionBox("art/select/use", "Use it") {
        PillRow {
            ActionPill("Fill", Icons.Filled.FormatColorFill, enabled = any) { studio.fillArea() }
            ActionPill("Clear", Icons.Filled.Delete, enabled = any) { studio.clearPixels() }
            ActionPill("Copy to a layer", Icons.Filled.ContentCopy, enabled = any) { studio.liftArea(false) }
            ActionPill("Cut to a layer", Icons.Filled.ContentCut, enabled = any) { studio.liftArea(true) }
            ActionPill("Mask from it", Icons.Filled.Tonality, enabled = any && ui.selected != null) { studio.addMask() }
        }
    }
    Hint("Brushes, the bucket and gradients only paint inside the area. A tap beside everything drops it.")
}
