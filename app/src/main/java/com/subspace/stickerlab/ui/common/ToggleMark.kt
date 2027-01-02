package com.subspace.stickerlab.ui.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp

internal val MARK_ON = Color(0xFF4CAF50)
private val MARK_ON_EDGE = Color(0xFF1B5E20)
private val MARK_OFF = Color(0xFF9A9EA8)
private val MARK_OFF_EDGE = Color(0xFF50545E)

/**
 * The sign of everything that stays on or off (toggles, one of several): half a capsule hanging from the top edge, gray, green
 * while it is on. What only does something when tapped has none, tabs have their line below. Null: none. Stands after the clip.
 */
fun Modifier.toggleMark(on: Boolean?): Modifier = if (on == null) this else drawWithContent {
    drawContent()
    val w = minOf(18.dp.toPx(), size.width * 0.5f); val h = 3.5.dp.toPx(); val edge = 1.dp.toPx(); val x = (size.width - w) / 2
    fun half(by: Float) = Path().apply {
        val r = CornerRadius(h - by)
        addRoundRect(RoundRect(Rect(Offset(x + by, 0f), Size(w - 2 * by, h - by)), bottomLeft = r, bottomRight = r))
    }
    drawPath(half(0f), if (on) MARK_ON_EDGE else MARK_OFF_EDGE)
    drawPath(half(edge), if (on) MARK_ON else MARK_OFF)
}
