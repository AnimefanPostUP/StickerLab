package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A group of settings inside a card: a thin outlined box whose small [title] sits in a gap of the
 * top line, on the left (like a form's fieldset). Tapping the title folds it; folded, the box
 * shrinks to a dashed outline with the title and [count] of settings. Deliberately unlike
 * the panel foldouts (a filled bar with an icon), so the two are not mixed up while scrolling.
 * Open / closed is kept in [Folds] under [key].
 */
@Composable
fun SectionBox(
    key: String,
    title: String,
    count: Int = 0,
    defaultOpen: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Folds.Init()
    val open = Folds.isOpen(key, defaultOpen)
    val line = if (open) MaterialTheme.colorScheme.outline.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
    val ink = if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    var labelWidth by remember { mutableIntStateOf(0) }
    val labelStart = 10.dp
    val half = 8.dp // the label's middle: where the top line runs
    Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(top = half)
                .drawBehind {
                    val sw = 1.dp.toPx()
                    val r = 8.dp.toPx()
                    val i = sw / 2
                    val w = size.width - i
                    val h = size.height - i
                    val gapA = labelStart.toPx() - 2.dp.toPx()
                    val gapB = gapA + labelWidth + 4.dp.toPx()
                    // a rounded rectangle, open on the top line where the title sits
                    val p = Path().apply {
                        moveTo(gapB, i)
                        lineTo(w - r, i)
                        arcTo(Rect(w - 2 * r, i, w, i + 2 * r), -90f, 90f, false)
                        lineTo(w, h - r)
                        arcTo(Rect(w - 2 * r, h - 2 * r, w, h), 0f, 90f, false)
                        lineTo(i + r, h)
                        arcTo(Rect(i, h - 2 * r, i + 2 * r, h), 90f, 90f, false)
                        lineTo(i, i + r)
                        arcTo(Rect(i, i, i + 2 * r, i + 2 * r), 180f, 90f, false)
                        lineTo(gapA, i)
                    }
                    drawPath(
                        p, line,
                        style = Stroke(sw, pathEffect = if (open) null else PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                    )
                }
                .padding(start = 6.dp, end = 6.dp, top = if (open) 10.dp else 0.dp, bottom = if (open) 4.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (open) content() else Spacer(Modifier.height(half))
        }
        // the title, in the gap of the top line
        Row(
            Modifier.padding(start = labelStart).height(half * 2)
                .onSizeChanged { labelWidth = it.width }
                .clip(RoundedCornerShape(4.dp))
                .clickable { Folds.set(key, !open) }
                .padding(end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (open) Icons.Filled.ArrowDropDown else Icons.Filled.ArrowRight, if (open) "Fold" else "Unfold", Modifier.size(14.dp), tint = ink)
            Text(
                title.uppercase() + if (!open && count > 0) "  ·  $count" else "",
                fontSize = 9.5.sp, lineHeight = 10.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1,
            )
        }
    }
}
