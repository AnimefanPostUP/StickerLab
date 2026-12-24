package com.subspace.stickerlab.ui.art

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.art.ArtBrush
import com.subspace.stickerlab.ui.editor.LocalLandscape
import com.subspace.stickerlab.ui.editor.VerticalSlider
import kotlin.math.sqrt

/* The tools beside the canvas: tool, colors, and the upright sliders of the tool in hand. */

private const val MAX_BRUSH = 400f
/** Brush size on a slider: small sizes get most of the way. */
internal fun sizeToSlide(size: Float) = sqrt(((size - 1f) / (MAX_BRUSH - 1f)).coerceIn(0f, 1f))
internal fun slideToSize(v: Float) = 1f + (MAX_BRUSH - 1f) * v * v
internal fun sizeText(size: Float) = if (size < 10f) "%.1f px".format(size) else "%.0f px".format(size)

private class Slide(val label: String, val value: Float, val color: Color, val text: String, val held: Boolean = false, val set: (ArtBrush, Float) -> ArtBrush)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArtRail(ui: ArtUi, studio: ArtStudio, ask: AskColor, onSizeHeld: (Boolean) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val tools: @Composable () -> Unit = {
        TOOL_GROUPS.forEachIndexed { i, group ->
            if (i > 0) HorizontalDivider(Modifier.padding(vertical = 1.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(3.dp), maxItemsInEachRow = 2) {
                group.forEach { t -> ToolButton(t.icon, t.label, ui.tool == t) { studio.setTool(t) } }
            }
        }
    }
    val colors: @Composable () -> Unit = {
        // the color in hand in front of the other one; a tap on the other one swaps them
        Box(Modifier.size(64.dp, 40.dp)) {
            Swatch(ui.color2, Modifier.align(Alignment.BottomEnd).size(32.dp, 26.dp), "Swap the colors") { studio.swapColors() }
            Swatch(ui.color, Modifier.align(Alignment.TopStart).size(42.dp, 30.dp), "Pick the color") { ask("Color", ui.color) { c, _ -> studio.setColor(c) } }
        }
    }
    val brush = ui.brush
    val slides = if (brush == null) emptyList() else listOf(
        Slide("Size", sizeToSlide(brush.size), Color(0xFF26A69A), sizeText(brush.size), held = true) { b, v -> b.copy(size = slideToSize(v)) },
        if (ui.tool == ArtTool.BLEND) Slide("Strength", brush.strength, accent, percent(brush.strength)) { b, v -> b.copy(strength = v.coerceAtLeast(0.02f)) }
        else Slide("Opacity", brush.opacity, accent, percent(brush.opacity)) { b, v -> b.copy(opacity = v.coerceAtLeast(0.02f)) },
        Slide("Hard", brush.hardness, Color(0xFFF9A825), percent(brush.hardness)) { b, v -> b.copy(hardness = v) },
        Slide("Steady", brush.stabilize, Color(0xFF7E57C2), percent(brush.stabilize)) { b, v -> b.copy(stabilize = v) },
    )
    val sliders: @Composable (Modifier, List<Slide>) -> Unit = { m, shown ->
        Column(m, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            shown.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    row.forEach { s ->
                        VerticalSlider(
                            s.label, s.value, 0f..1f, s.color, { v -> if (s.held) onSizeHeld(true); studio.editBrush { s.set(it, v) } }, { if (s.held) onSizeHeld(false) },
                            Modifier.weight(1f).fillMaxHeight(),
                        ) { s.text }
                    }
                }
            }
        }
    }
    val rail = Modifier.fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(horizontal = 4.dp, vertical = 5.dp)
    if (LocalLandscape.current) Row(Modifier.width(if (slides.isEmpty()) ART_RAIL else ART_RAIL * 2).then(rail), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
        ) { colors(); tools() }
        if (slides.isNotEmpty()) sliders(Modifier.weight(1f).fillMaxHeight(), slides)
    } else Column(Modifier.width(ART_RAIL).then(rail), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Column(
            Modifier.weight(1f, fill = slides.isEmpty()).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
        ) { tools() }
        colors()
        // (upright there is room for the two used most; the Tool tab has them all)
        if (slides.isNotEmpty()) sliders(Modifier.fillMaxWidth().height(150.dp), slides.take(2))
    }
}
