package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import com.subspace.stickerlab.data.EffectMask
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

internal val MASK_TILES: List<MaskPic> = listOf(
    MaskPic(EffectMask.SO_FAR, "So far") { ink -> scale(0.82f, 0.82f, Offset(2f, 22f)) { drawPath(starPath(), ink) }; drawPath(spark(19f, 5f, 4.5f), ink) },
    MaskPic(EffectMask.ELEMENT, "Alone") { ink -> drawPath(starPath(), ink) },
    MaskPic(EffectMask.EFFECT_BEFORE, "Before") { ink ->
        drawPath(spark(8f, 12f, 8f), ink); drawPath(spark(19f, 12f, 4.5f), ink, style = Stroke(1.2f, join = StrokeJoin.Round), alpha = FAINT + 0.2f)
    },
    MaskPic(EffectMask.FIRST + Masks.FROM_EFFECT, "Effect") { ink -> drawPath(spark(9f, 14f, 8.5f), ink); drawPath(spark(19f, 6f, 4.5f), ink) },
    MaskPic(EffectMask.FIRST + Masks.FROM_PICKED, "Layer") { ink -> plane(ink, 6f, false); plane(ink, 12f, true); plane(ink, 18f, false) },
    MaskPic(EffectMask.FIRST + Masks.FROM_BEHIND, "Behind") { ink -> card(ink, 8f, 3f, 14f, 13f, true); card(ink, 2f, 8f, 14f, 13f, false) },
    MaskPic(EffectMask.FIRST + Masks.FROM_BELOW, "Below") { ink -> plane(ink, 5.5f, false); plane(ink, 13f, true); plane(ink, 18.5f, true) },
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

/** One source: its picture over a short name; held, the property panel of [path]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MaskTile(t: MaskPic, name: String, on: Boolean, modifier: Modifier, path: String, onPick: () -> Unit) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(8.dp); val ink = if (on) c.onPrimary else c.onSurfaceVariant
    val host = com.subspace.stickerlab.ui.common.LocalPropHost.current
    Column(
        modifier.height(42.dp).clip(shape).background(if (on) c.primary else c.surfaceContainerHighest).border(1.dp, if (on) c.primary else c.outlineVariant, shape)
            .combinedClickable(onLongClick = host?.let { { it.open(path) } }, onClick = onPick)
            .semantics(mergeDescendants = true) { contentDescription = "Mask from: $name"; role = Role.RadioButton; selected = on },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Pic(20) { t.draw(this, ink) }
        Text(t.short, fontSize = 9.sp, lineHeight = 11.sp, letterSpacing = 0.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.Medium, color = if (on) c.onPrimary else c.onSurface)
    }
}
