package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.PreviewBackground
import kotlin.math.min
import kotlin.math.roundToInt

/** The square GIF frame inside a [w] × [h] area (with a margin). */
private fun frameRect(w: Float, h: Float, margin: Float): Rect {
    val side = min(w, h) - 2 * margin
    return Rect(Offset((w - side) / 2, (h - side) / 2), Size(side, side))
}

/**
 * The animation preview: the current [frame] on the preview background, inside a dashed
 * outline of the GIF's bounds. While picking a color ([eyedrop]) the imported sticker is shown
 * instead and a tap reports the normalized position on it ([onPick]); otherwise a tap toggles play.
 */
@Composable
fun PreviewCanvas(
    frame: ImageBitmap?,
    source: ImageBitmap?,
    eyedrop: Boolean,
    background: PreviewBackground,
    custom: Color,
    matte: Color,
    onTap: () -> Unit,
    onPick: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    overlay: Overlay = Overlay(),
    /** Anchor mode: taps and drags place the current target ([onPlace]: normalized frame position, final = gesture ended). */
    placing: Boolean = false,
    onPlace: (Float, Float, Boolean) -> Unit = { _, _, _ -> },
) {
    val tap by rememberUpdatedState(onTap)
    val pick by rememberUpdatedState(onPick)
    val place by rememberUpdatedState(onPlace)
    val eye by rememberUpdatedState(eyedrop)
    val src by rememberUpdatedState(source)
    val outline = MaterialTheme.colorScheme.outline
    val accent = MaterialTheme.colorScheme.primary
    val measurer = rememberTextMeasurer()
    Canvas(
        modifier.fillMaxSize().pointerInput(placing) {
            detectTapGestures { p ->
                val s = src
                val fr = frameRect(size.width.toFloat(), size.height.toFloat(), 12.dp.toPx())
                if (eye && s != null) {
                    val r = fitRect(fr, s.width, s.height)
                    pick((p.x - r.left) / r.width, (p.y - r.top) / r.height)
                } else if (placing) {
                    place((p.x - fr.left) / fr.width, (p.y - fr.top) / fr.height, true)
                } else tap()
            }
        }.pointerInput(placing) {
            if (!placing) return@pointerInput
            var last = Offset.Zero
            detectDragGestures(
                onDragStart = { p ->
                    last = p
                    val fr = frameRect(size.width.toFloat(), size.height.toFloat(), 12.dp.toPx())
                    place((p.x - fr.left) / fr.width, (p.y - fr.top) / fr.height, false)
                },
                onDragEnd = {
                    val fr = frameRect(size.width.toFloat(), size.height.toFloat(), 12.dp.toPx())
                    place((last.x - fr.left) / fr.width, (last.y - fr.top) / fr.height, true)
                },
            ) { ch, _ ->
                last = ch.position
                val fr = frameRect(size.width.toFloat(), size.height.toFloat(), 12.dp.toPx())
                place((last.x - fr.left) / fr.width, (last.y - fr.top) / fr.height, false)
            }
        },
    ) {
        val r = frameRect(size.width, size.height, 12.dp.toPx())
        drawPreviewBackground(r, background, custom, matte)
        val img = if (eyedrop) source else frame
        if (img != null) {
            val d = if (eyedrop) fitRect(r, img.width, img.height) else r
            drawImage(
                img, IntOffset.Zero, IntSize(img.width, img.height),
                IntOffset(d.left.roundToInt(), d.top.roundToInt()), IntSize(d.width.roundToInt(), d.height.roundToInt()),
                filterQuality = FilterQuality.Medium,
            )
        }
        drawRect(
            outline.copy(alpha = 0.7f), r.topLeft, r.size,
            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
        )
        if (!eyedrop) drawOverlay(overlay, r, accent, measurer, placing)
    }
}

/** Selection outline, named anchors and the selected element's own effect points over the frame [r]. */
private fun DrawScope.drawOverlay(o: Overlay, r: Rect, accent: Color, measurer: TextMeasurer, placing: Boolean) {
    fun pt(x: Float, y: Float) = Offset(r.left + x * r.width, r.top + y * r.height)
    if (o.selection.size == 4) {
        val path = Path()
        o.selection.forEachIndexed { i, (x, y) -> val p = pt(x, y); if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
        path.close()
        drawPath(path, accent.copy(alpha = if (placing) 0.9f else 0.45f), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
    }
    if (o.parentLine.size == 2) {
        val (a, b) = o.parentLine.map { (x, y) -> pt(x, y) }
        drawLine(accent.copy(alpha = 0.5f), a, b, 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx())))
        drawCircle(accent.copy(alpha = 0.6f), 2.5.dp.toPx(), a)
    }
    o.empties.forEach { e ->
        val p = pt(e.x, e.y)
        val c = if (e.selected) accent else Color(0xFFFFC107)
        val w = (if (e.selected) 2f else 1.3f).dp.toPx()
        listOf(pt(e.ax, e.ay), pt(e.bx, e.by)).forEachIndexed { i, q ->
            val back = Offset(2 * p.x - q.x, 2 * p.y - q.y)
            drawLine(Color.Black.copy(alpha = 0.45f), back, q, w + 2.dp.toPx())
            drawLine(if (i == 0) c else c.copy(alpha = 0.75f), back, q, w)
        }
        drawCircle(c, 3.dp.toPx(), p, style = Stroke(w))
    }
    o.selectionCenter?.let { (x, y) ->
        val p = pt(x, y)
        drawLine(accent.copy(alpha = 0.6f), p.copy(x = p.x - 5.dp.toPx()), p.copy(x = p.x + 5.dp.toPx()), 1.dp.toPx())
        drawLine(accent.copy(alpha = 0.6f), p.copy(y = p.y - 5.dp.toPx()), p.copy(y = p.y + 5.dp.toPx()), 1.dp.toPx())
    }
    fun mark(m: AnchorMark, diamond: Boolean) {
        val p = pt(m.x, m.y)
        val c = Color(m.color)
        val rad = (if (m.selected) 8 else 6).dp.toPx()
        if (diamond) {
            val path = Path().apply { moveTo(p.x, p.y - rad); lineTo(p.x + rad, p.y); lineTo(p.x, p.y + rad); lineTo(p.x - rad, p.y); close() }
            drawPath(path, Color.Black.copy(alpha = 0.5f), style = Stroke(3.dp.toPx()))
            drawPath(path, c, style = Stroke(1.6.dp.toPx()))
        } else {
            drawCircle(Color.Black.copy(alpha = 0.5f), rad, p, style = Stroke(3.dp.toPx()))
            drawCircle(c, rad, p, style = Stroke(1.6.dp.toPx()))
            drawCircle(c, 1.8.dp.toPx(), p)
        }
        if (m.selected) drawCircle(Color.White, rad + 3.dp.toPx(), p, style = Stroke(1.dp.toPx()))
        val label = measurer.measure(m.name, TextStyle(fontSize = 10.sp, color = Color.White))
        val tl = Offset(p.x + rad + 2.dp.toPx(), p.y - label.size.height / 2f)
        drawRect(Color.Black.copy(alpha = 0.55f), tl, Size(label.size.width.toFloat() + 4.dp.toPx(), label.size.height.toFloat()))
        drawText(label, topLeft = tl.copy(x = tl.x + 2.dp.toPx()))
    }
    o.pivots.forEach { mark(it, diamond = true) }
    o.anchors.forEach { mark(it, diamond = false) }
}

private fun fitRect(r: Rect, w: Int, h: Int): Rect {
    val s = min(r.width / w, r.height / h)
    val dw = w * s; val dh = h * s
    return Rect(Offset(r.left + (r.width - dw) / 2, r.top + (r.height - dh) / 2), Size(dw, dh))
}

fun DrawScope.drawPreviewBackground(r: Rect, bg: PreviewBackground, custom: Color, matte: Color) {
    clipRect(r.left, r.top, r.right, r.bottom) {
        when (bg) {
            PreviewBackground.WHITE -> drawRect(Color.White, r.topLeft, r.size)
            PreviewBackground.BLACK -> drawRect(Color.Black, r.topLeft, r.size)
            PreviewBackground.GREEN -> drawRect(Color(0xFF00C853), r.topLeft, r.size)
            PreviewBackground.CUSTOM -> drawRect(custom, r.topLeft, r.size)
            PreviewBackground.MATTE -> drawRect(matte, r.topLeft, r.size)
            // typical messenger chat wallpapers
            PreviewBackground.CHAT_LIGHT -> drawRect(Color(0xFFE6DDD4), r.topLeft, r.size)
            PreviewBackground.CHAT_DARK -> drawRect(Color(0xFF0B141A), r.topLeft, r.size)
            PreviewBackground.CHECKER_LIGHT -> checker(r, Color(0xFFF2F2F2), Color(0xFFD4D4D4))
            PreviewBackground.CHECKER_DARK -> checker(r, Color(0xFF2E2E2E), Color(0xFF3F3F3F))
        }
    }
}

private fun DrawScope.checker(r: Rect, a: Color, b: Color) {
    val cell = 12f * density
    drawRect(a, r.topLeft, r.size)
    var y = r.top
    var row = 0
    while (y < r.bottom) {
        var x = r.left + if (row % 2 == 0) 0f else cell
        while (x < r.right) {
            drawRect(b, Offset(x, y), Size(cell, cell))
            x += cell * 2
        }
        y += cell
        row++
    }
}

/** Round tonal icon button with a tap and a long-press action (as in StickerCreator). */
@Composable
fun HoldIconButton(icon: ImageVector, label: String, checked: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val bg = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
    val fg = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(bg)
            .combinedClickable(
                onClickLabel = label,
                onClick = onClick,
                onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onLongClick() },
            ),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(20.dp), tint = fg) }
}

/** 3 × 3 grid of preview backgrounds, and the custom color below it. */
@Composable
fun BackgroundGrid(
    selected: PreviewBackground,
    custom: Color,
    matte: Color,
    onSelect: (PreviewBackground) -> Unit,
    onEditCustom: () -> Unit,
) {
    Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PreviewBackground.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { b ->
                    val sel = b == selected
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(92.dp)) {
                        Canvas(
                            Modifier.size(width = 92.dp, height = 40.dp).clip(RoundedCornerShape(8.dp))
                                .border(if (sel) 3.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else Color.Gray, RoundedCornerShape(8.dp))
                                .clickable { onSelect(b) },
                        ) { drawPreviewBackground(Rect(Offset.Zero, size), b, custom, matte) }
                        Text(b.label, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
        }
        TextButton(onClick = onEditCustom) {
            Box(Modifier.size(18.dp).background(custom, RoundedCornerShape(4.dp)).border(1.dp, Color.Gray, RoundedCornerShape(4.dp)))
            Icon(Icons.Filled.Edit, null, Modifier.padding(start = 6.dp).size(16.dp))
            Text(" Custom color", fontSize = 12.sp)
        }
    }
}
