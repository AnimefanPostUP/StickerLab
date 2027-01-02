package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectMask
import com.subspace.stickerlab.data.MaskSetup
import com.subspace.stickerlab.data.Masks

/** A source of an effect's mask as a picture on 24 x 24: what is solid in it is what it is cut to. */
internal class MaskPic(val source: Int, val short: String, val draw: DrawScope.(Color) -> Unit)

private val THIN = Stroke(1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private const val FAINT = 0.45f

private fun DrawScope.card(ink: Color, x: Float, y: Float, w: Float, h: Float, solid: Boolean) {
    val at = Offset(x, y); val size = Size(w, h); val round = CornerRadius(2.5f)
    if (solid) drawRoundRect(ink, at, size, round) else drawRoundRect(ink, at, size, round, style = THIN, alpha = FAINT + 0.2f)
}
private fun DrawScope.plane(ink: Color, y: Float, solid: Boolean) {
    val p = Path().apply { moveTo(12f, y - 4f); lineTo(22f, y); lineTo(12f, y + 4f); lineTo(2f, y); close() }
    if (solid) drawPath(p, ink) else drawPath(p, ink, style = THIN, alpha = FAINT + 0.2f)
}
private fun spark(x: Float, y: Float, r: Float) = Path().apply {
    val k = r * 0.22f
    moveTo(x, y - r); lineTo(x + k, y - k); lineTo(x + r, y); lineTo(x + k, y + k); lineTo(x, y + r); lineTo(x - k, y + k); lineTo(x - r, y); lineTo(x - k, y - k); close()
}

/** One effect of three in a row, the Mask's place at the end or at the start: the one next to it. */
private fun DrawScope.beside(ink: Color, after: Boolean) {
    val x = if (after) 16f else 8f
    drawPath(spark(x, 12f, 7.5f), ink)
    drawLine(ink, Offset(if (after) 4f else 20f, 3f), Offset(if (after) 4f else 20f, 21f), 2f, StrokeCap.Round, alpha = FAINT + 0.2f)
}

/** What a Mask effect cuts: the effects in a row, the Mask between them as a line; what is solid is cut. */
internal val CUTS_TILES: List<MaskPic> = listOf(
    Triple(0, "All before", listOf(0, 1)), Triple(Masks.CUTS_EFFECT_BEFORE, "Before", listOf(1)), Triple(Masks.CUTS_EFFECT, "After", listOf(2)), Triple(Masks.CUTS_AFTER, "All after", listOf(2, 3)),
).map { (source, short, cut) ->
    MaskPic(source, short) { ink ->
        drawLine(ink, Offset(12f, 3f), Offset(12f, 21f), 1.8f, StrokeCap.Round)
        for ((k, x) in listOf(2.2f, 7.6f, 16.4f, 21.8f).withIndex()) if (k in cut) drawCircle(ink, 2.4f, Offset(x, 12f)) else drawCircle(ink, 1.8f, Offset(x, 12f), style = Stroke(1.1f), alpha = FAINT + 0.2f)
    }
}

/** Five a row: of the element and its effects, of whole layers, the rest. */
internal val MASK_TILES: List<MaskPic> = listOf(
    MaskPic(EffectMask.SO_FAR, "So far") { ink -> scale(0.82f, 0.82f, Offset(2f, 22f)) { drawPath(starPath(), ink) }; drawPath(spark(19f, 5f, 4.5f), ink) },
    MaskPic(EffectMask.ELEMENT, "Alone") { ink -> drawPath(starPath(), ink) },
    MaskPic(EffectMask.EFFECT_BEFORE, "Fx before") { ink -> beside(ink, false) },
    MaskPic(EffectMask.EFFECT_AFTER, "Fx after") { ink -> beside(ink, true) },
    MaskPic(EffectMask.FIRST + Masks.FROM_EFFECT, "Pick fx") { ink -> drawPath(spark(9f, 14f, 8.5f), ink); drawPath(spark(19f, 6f, 4.5f), ink) },
    MaskPic(EffectMask.FIRST + Masks.FROM_BEHIND, "Behind") { ink -> card(ink, 8f, 3f, 14f, 13f, true); card(ink, 2f, 8f, 14f, 13f, false) },
    MaskPic(EffectMask.fromMasks(Masks.FROM_FRONT), "In front") { ink -> card(ink, 8f, 3f, 14f, 13f, false); card(ink, 2f, 8f, 14f, 13f, true) },
    MaskPic(EffectMask.FIRST + Masks.FROM_BELOW, "All below") { ink -> plane(ink, 5.5f, false); plane(ink, 13f, true); plane(ink, 18.5f, true) },
    MaskPic(EffectMask.fromMasks(Masks.FROM_ABOVE), "All above") { ink -> plane(ink, 5.5f, true); plane(ink, 11f, true); plane(ink, 18.5f, false) },
    MaskPic(EffectMask.FIRST + Masks.FROM_PICKED, "Pick layer") { ink -> plane(ink, 6f, false); plane(ink, 12f, true); plane(ink, 18f, false) },
    MaskPic(EffectMask.FIRST + Masks.FROM_CHILDREN, "Children") { ink ->
        card(ink, 8f, 2f, 8f, 6f, false)
        drawPath(Path().apply { moveTo(12f, 8f); lineTo(12f, 12f); moveTo(6f, 15f); lineTo(6f, 12f); lineTo(18f, 12f); lineTo(18f, 15f) }, ink, style = THIN, alpha = FAINT + 0.2f)
        card(ink, 2f, 15f, 8f, 7f, true); card(ink, 14f, 15f, 8f, 7f, true)
    },
    MaskPic(EffectMask.FIRST + Masks.FROM_SHAPE, "Shape") { ink ->
        drawPath(Path().apply { moveTo(12f, 21f); cubicTo(-3f, 11f, 4f, 0f, 12f, 7f); cubicTo(20f, 0f, 27f, 11f, 12f, 21f); close() }, ink)
    },
    MaskPic(EffectMask.FIRST + Masks.FROM_TRAIL, "Trail") { ink ->
        drawPath(Path().apply { moveTo(1f, 19f); cubicTo(8f, 20f, 9f, 4f, 20f, 4f); cubicTo(24f, 5f, 24f, 10f, 20f, 11f); cubicTo(13f, 11f, 11f, 21f, 1f, 19f); close() }, ink)
    },
    MaskPic(EffectMask.FIRST + Masks.FROM_GRAB, "Grab") { ink ->
        drawPath(Path().apply { moveTo(12f, 2f); lineTo(12f, 13f); moveTo(7.5f, 9f); lineTo(12f, 13.5f); lineTo(16.5f, 9f) }, ink, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(Path().apply { moveTo(2f, 14f); lineTo(7f, 14f); lineTo(9f, 17f); lineTo(15f, 17f); lineTo(17f, 14f); lineTo(22f, 14f); lineTo(22f, 22f); lineTo(2f, 22f); close() }, ink)
    },
    MaskPic(EffectMask.FIRST + Masks.FROM_BUFFER, "Buffer") { ink ->
        for (y in 0..2) for (x in 0..2) drawRoundRect(ink, Offset(2f + x * 7.2f, 2f + y * 7.2f), Size(5.6f, 5.6f), CornerRadius(1.2f), alpha = if ((x + y) % 2 == 0) 1f else FAINT)
    },
)

/** One source (or what is cut): its picture over a short name, [name] in full; held, the property panel of [path]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MaskTile(t: MaskPic, name: String, on: Boolean, modifier: Modifier, path: String, tint: Color? = null, onPick: () -> Unit) {
    val c0 = MaterialTheme.colorScheme; val shape = RoundedCornerShape(8.dp)
    // [tint]: the color of its group instead of the app's blue
    val c = if (tint == null) c0 else c0.copy(primary = tint, onPrimary = if (tint.luminance() > 0.45f) Color.Black else Color.White)
    val ink = if (on) c.onPrimary else c.onSurfaceVariant
    val host = com.subspace.stickerlab.ui.common.LocalPropHost.current
    Column(
        modifier.height(42.dp).clip(shape).background(if (on) c.primary else c.surfaceContainerHighest).border(1.dp, if (on) c.primary else c.outlineVariant, shape).toggleMark(on)
            .combinedClickable(onLongClick = host?.let { { it.open(path) } }, onClick = onPick)
            .semantics(mergeDescendants = true) { contentDescription = name; role = Role.RadioButton; selected = on },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Pic(20) { t.draw(this, ink) }
        Text(t.short, fontSize = 9.sp, lineHeight = 11.sp, letterSpacing = 0.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.Medium, color = if (on) c.onPrimary else c.onSurface)
    }
}

/** The mask copied last ([MaskBar]); it stays over projects while the app runs. */
internal object MaskClipboard { var copied: MaskSetup? by mutableStateOf(null) }

private fun ring(ink: Color, r: Float, w: Float, scope: DrawScope) = scope.drawCircle(ink, r, Offset(12f, 12f), style = Stroke(w))
private fun rays(): Path = Path().apply { for (k in 0 until 8) { val a = k * (Math.PI / 4).toFloat(); val x = kotlin.math.cos(a); val y = kotlin.math.sin(a); moveTo(12f + 8f * x, 12f + 8f * y); lineTo(12f + 11f * x, 12f + 11f * y) } }
/** All of the picture but [hole]. */
private fun without(hole: Path) = Path().apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd; addRoundRect(androidx.compose.ui.geometry.RoundRect(1f, 1f, 23f, 23f, CornerRadius(3f))); addPath(hole) }

/** The pictures of [MaskSetup.PRESETS]: what is solid is kept. */
private fun DrawScope.presetPic(name: String, ink: Color) {
    fun tile(source: Int) = MASK_TILES.first { it.source == source }.draw(this, ink)
    val small = Path().apply { addPath(starPath()); transform(androidx.compose.ui.graphics.Matrix().apply { translate(12f, 12f); scale(0.75f, 0.75f); translate(-12f, -12f) }) }
    when (name) {
        "Soft edge" -> { for (k in 0..3) scale(1f - k * 0.17f, 1f - k * 0.17f, Offset(12f, 12f)) { drawPath(starPath(), ink, alpha = 0.3f) } }
        "Around it" -> drawPath(without(small), ink)
        "Half strong" -> { drawPath(starPath(), ink, alpha = 0.45f); drawPath(starPath(), ink, style = Stroke(1.2f, join = StrokeJoin.Round)) }
        "Bright parts" -> { drawCircle(ink, 5.5f, Offset(12f, 12f)); drawPath(rays(), ink, style = Stroke(2f, cap = StrokeCap.Round)) }
        "Dark parts" -> drawPath(Path().apply { moveTo(15f, 2f); cubicTo(4f, 1f, -1f, 13f, 6f, 19f); cubicTo(11f, 24f, 20f, 22f, 22f, 15f); cubicTo(13f, 18f, 8f, 10f, 15f, 2f); close() }, ink)
        "Last effect" -> tile(EffectMask.EFFECT_BEFORE)
        "Around last" -> drawPath(without(spark(12f, 12f, 9f)), ink)
        "Layer behind" -> tile(EffectMask.FIRST + Masks.FROM_BEHIND)
        "Next effect" -> tile(EffectMask.EFFECT_AFTER)
        "In front" -> tile(EffectMask.fromMasks(Masks.FROM_FRONT))
        "All above" -> tile(EffectMask.fromMasks(Masks.FROM_ABOVE))
        "All below" -> tile(EffectMask.FIRST + Masks.FROM_BELOW)
        "Children" -> tile(EffectMask.FIRST + Masks.FROM_CHILDREN)
        "Circle" -> drawCircle(ink, 9.5f, Offset(12f, 12f))
        "Hole" -> drawPath(without(Path().apply { addOval(androidx.compose.ui.geometry.Rect(5f, 5f, 19f, 19f)) }), ink)
        "Heart" -> tile(EffectMask.FIRST + Masks.FROM_SHAPE)
        else -> drawPath(starPath(), ink)
    }
}

/**
 * On top of a mask's settings: copy them, paste them onto this one ([set]), take a preset (shown in the bar's place below it while open), or
 * have the preview show the mask itself ([view], [onView]).
 */
@Composable
internal fun MaskBar(m: Effect, elId: String, view: Boolean, onView: () -> Unit, set: (Effect) -> Unit) {
    val c = MaterialTheme.colorScheme
    var presets by remember(m.id) { mutableStateOf(false) }
    val now = MaskSetup.of(m)
    val copied = MaskClipboard.copied
    @Composable
    fun button(label: String, says: String, icon: androidx.compose.ui.graphics.vector.ImageVector, lit: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
        val shape = RoundedCornerShape(8.dp); val ink = (if (lit) c.onPrimary else c.onSurface).copy(alpha = if (enabled) 1f else 0.35f)
        Row(
            modifier.height(30.dp).clip(shape).background(if (lit) c.primary else c.surfaceContainerHighest).border(1.dp, if (lit) c.primary else c.outlineVariant, shape)
                .clickable(enabled, onClick = onClick).semantics(mergeDescendants = true) { contentDescription = says; role = Role.Button },
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, Modifier.size(15.dp), tint = ink); Spacer(Modifier.width(4.dp))
            Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.Medium, color = ink)
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            // (lit: what is copied is what it is set to)
            button("Copy", "Copy the mask", Icons.Filled.ContentCopy, copied == now, true, Modifier.weight(1f)) { MaskClipboard.copied = now }
            button("Paste", "Paste the mask", Icons.Filled.ContentPaste, false, copied != null && copied != now, Modifier.weight(1f)) { MaskClipboard.copied?.let { set(it.on(m, elId)) } }
            button("Presets", if (presets) "Close the mask presets" else "Mask presets", Icons.Filled.Style, presets, true, Modifier.weight(1f)) { presets = !presets }
            button("Show", if (view) "Show the scene again" else "Show the mask in the preview", if (view) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, view, true, Modifier.weight(1f), onView)
        }
        if (presets) MaskSetup.PRESETS.chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { (name, p) ->
                    val on = p == now; val shape = RoundedCornerShape(8.dp); val ink = if (on) c.onPrimary else c.onSurfaceVariant
                    Column(
                        Modifier.weight(1f).height(44.dp).clip(shape).background(if (on) c.primary else c.surfaceContainerHighest).border(1.dp, if (on) c.primary else c.outlineVariant, shape).toggleMark(on)
                            .clickable { set(p.on(m, elId)) }.semantics(mergeDescendants = true) { contentDescription = "Mask preset: $name"; role = Role.RadioButton; selected = on },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Pic(20) { presetPic(name, ink) }
                        Text(name, fontSize = 9.sp, lineHeight = 11.sp, letterSpacing = 0.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.Medium, color = if (on) c.onPrimary else c.onSurface)
                    }
                }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
