package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.HoldHint

/** The mark on things that do something when held (Settings › Hold hints). */
val LocalHoldHint = compositionLocalOf { HoldHint.HAT }

/** A purple that reads on light and dark surfaces alike. */
private val HINT_PURPLE = Color(0xFF9466E0)

/**
 * A tiny purple mark in the bottom right corner: holding this does something (other than a tap).
 * [enabled] false = no mark (e.g. holding does nothing for this one, or it is not the first of a
 * list: see [HoldMarks]). Put it before a clip, so a round button keeps its mark in the free
 * corner; inside rounded corners give an [inset] of about a third of the corner radius, so the
 * mark is not cut off.
 */
fun Modifier.holdHint(enabled: Boolean = true, inset: Dp = 1.5.dp): Modifier = if (!enabled) this else composed {
    val kind = LocalHoldHint.current
    if (kind == HoldHint.OFF) Modifier
    else Modifier.drawWithContent {
        drawContent()
        val s = 5.dp.toPx()
        val i = inset.toPx()
        val r = size.width - i
        val b = size.height - i
        when (kind) {
            // a little dome on a brim: a button / hat
            HoldHint.HAT -> {
                val w = s * 1.1f
                val brim = 1.dp.toPx()
                drawArc(HINT_PURPLE, 180f, 180f, true, Offset(r - w - brim * 0.5f, b - brim - w * 0.6f), Size(w, w * 1.2f))
                drawRect(HINT_PURPLE, Offset(r - w - brim, b - brim), Size(w + brim, brim))
            }
            HoldHint.DOT -> drawCircle(HINT_PURPLE, s * 0.4f, Offset(r - s * 0.4f, b - s * 0.4f))
            HoldHint.SQUARE -> drawRect(HINT_PURPLE, Offset(r - s * 0.7f, b - s * 0.7f), Size(s * 0.7f, s * 0.7f))
            HoldHint.TRIANGLE -> drawPath(
                Path().apply { moveTo(r, b - s); lineTo(r, b); lineTo(r - s, b); close() },
                HINT_PURPLE,
            )
            HoldHint.OFF -> {}
        }
    }
}

/**
 * The hold mark of a list of alike things (tiles of a menu, rows): only the first one that can
 * be held shows it, so the list is not covered in marks. Keep one per list with
 * [rememberHoldMarks]; each item asks [first] with its own key.
 */
class HoldMarks {
    private var claimed: Any? = null

    /** True for the first item that asks (in the order they are drawn), and for it again later. */
    fun first(key: Any): Boolean {
        if (claimed == null) claimed = key
        return claimed == key
    }
}

/** A [HoldMarks] for one list; [keys]: what changes the list (search, tab…), so it is asked anew. */
@androidx.compose.runtime.Composable
fun rememberHoldMarks(vararg keys: Any?): HoldMarks = androidx.compose.runtime.remember(*keys) { HoldMarks() }

/** The list the tiles below belong to (null = not in a list: every one is marked). */
val LocalHoldMarks = compositionLocalOf<HoldMarks?> { null }

/** Settings row: which mark (or none) shows that something can be held, each choice with a sample. */
@androidx.compose.runtime.Composable
fun HoldHintSetting(value: HoldHint, onChange: (HoldHint) -> Unit) {
    androidx.compose.foundation.layout.Column(Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
        androidx.compose.material3.Text(
            "Hold hints: a small purple mark on buttons that do something else when held (in a list: on the first one)",
            fontSize = 12.sp, lineHeight = 15.sp,
        )
        androidx.compose.foundation.layout.Row(
            Modifier.padding(top = 4.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
        ) {
            HoldHint.entries.forEach { h ->
                androidx.compose.material3.FilterChip(
                    h == value, { onChange(h) },
                    label = { androidx.compose.material3.Text(h.label, fontSize = 11.sp, maxLines = 1) },
                    leadingIcon = if (h == HoldHint.OFF) null else ({
                        // the mark on a tiny button, as it looks in the app
                        CompositionLocalProvider(LocalHoldHint provides h) {
                            androidx.compose.foundation.layout.Box(
                                Modifier.holdHint().size(14.dp).padding(2.dp)
                                    .background(androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(3.dp)),
                            )
                        }
                    }),
                    modifier = Modifier.height(30.dp).toggleMark(h == value),
                )
            }
        }
    }
}
