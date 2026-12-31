package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.DirSign
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.ui.common.SegmentedCells
import kotlin.math.cos
import kotlin.math.sin

private const val CELL = 32

/**
 * A direction setting in one row: its name with what is picked, and a small arrow for each option ([signs]); more than six
 * go below the name.
 */
@Composable
internal fun DirectionRow(spec: ParamSpec, value: Float, signs: List<DirSign>, onName: (() -> Unit)?, onPick: (Float) -> Unit) {
    val at = Math.round(value)
    val name: @Composable (Modifier) -> Unit = { mod ->
        Column(mod.padding(start = 4.dp, end = 4.dp).clip(RoundedCornerShape(6.dp)).then(if (onName != null) Modifier.clickable(onClick = onName) else Modifier)) {
            Text(spec.label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(spec.options.getOrElse(at) { "" }, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val cells: @Composable () -> Unit = {
        ArrowCells(signs, spec.options, { it == at }, Modifier.width((signs.size * CELL + 8).dp)) { onPick(it.toFloat()) }
    }
    if (signs.size <= 6) Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) { name(Modifier.weight(1f)); cells() }
    else Column(Modifier.fillMaxWidth().padding(vertical = 1.dp)) { name(Modifier.fillMaxWidth()); Row { cells(); Spacer(Modifier.weight(1f)) } }
}

/** [signs] as one bar of small arrows. */
@Composable
internal fun ArrowCells(signs: List<DirSign>, names: List<String>, on: (Int) -> Boolean, modifier: Modifier, onPick: (Int) -> Unit) = SegmentedCells(signs.size, on, modifier, onClick = onPick) { i, sel ->
    val c = MaterialTheme.colorScheme
    SignGlyph(signs[i], if (sel) c.onPrimary else c.onSurfaceVariant, Modifier.size(18.dp).semantics { contentDescription = names[i]; selected = sel })
}

@Composable
internal fun SignGlyph(s: DirSign, color: Color, modifier: Modifier) = Canvas(modifier) {
    val r = size.minDimension / 2f
    when (s) {
        is DirSign.Arrow -> arrow(s.deg, -r * 0.85f, r * 0.85f, color)
        is DirSign.Both -> { arrow(s.deg, 0f, r * 0.95f, color); arrow(s.deg + 180f, 0f, r * 0.95f, color) }
        DirSign.All -> for (k in 0..3) arrow(k * 90f, r * 0.15f, r, color, 0.32f)
        DirSign.Corners -> for (k in 0..3) arrow(45f + k * 90f, r * 0.3f, r * 1.15f, color, 0.32f)
        DirSign.Middle -> { drawCircle(color, r * 0.28f); drawCircle(color, r * 0.8f, style = Stroke(1.5.dp.toPx())) }
        // the pips of a die
        DirSign.Random -> for ((x, y) in listOf(-1 to -1, 1 to -1, 0 to 0, -1 to 1, 1 to 1)) drawCircle(color, r * 0.17f, center + Offset(x * r * 0.55f, y * r * 0.55f))
        DirSign.None -> { drawCircle(color, r * 0.75f, style = Stroke(1.5.dp.toPx())); drawLine(color, center + Offset(-r, r) * 0.53f, center + Offset(r, -r) * 0.53f, 1.5.dp.toPx()) }
        // a dial with its hand
        DirSign.Free -> { drawCircle(color, r * 0.9f, style = Stroke(1.5.dp.toPx())); arrow(35f, -r * 0.1f, r * 0.72f, color, 0.36f) }
    }
}

/** From [from] to [to] px out from the middle, [deg] clockwise from up. */
private fun DrawScope.arrow(deg: Float, from: Float, to: Float, color: Color, head: Float = 0.5f) {
    val a = Math.toRadians(deg.toDouble()); val d = Offset(sin(a).toFloat(), -cos(a).toFloat()); val side = Offset(-d.y, d.x)
    val w = 1.7.dp.toPx(); val tip = center + d * to; val h = size.minDimension / 2f * head
    drawLine(color, center + d * from, tip, w, StrokeCap.Round)
    drawLine(color, tip, tip - d * h + side * h, w, StrokeCap.Round); drawLine(color, tip, tip - d * h - side * h, w, StrokeCap.Round)
}
