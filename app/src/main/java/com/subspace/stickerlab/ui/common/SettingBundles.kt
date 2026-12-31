package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The "Settings layout" app setting: true = the settings of an effect / motion card are bundled
 * behind category buttons on top of them and the picked bundle shows in a container ([SettingBundles]);
 * false = every group is its own foldout box ([SectionBox]), all below each other.
 */
val LocalBundleTabs = compositionLocalOf { true }

/** One group of settings of a [SettingBundle]: a [SectionBox] in the foldout layout. */
class SettingPart(
    val key: String,
    val title: String,
    val count: Int = 0,
    // ---- with bubbles ([BubbleGroups])
    /** Its title there, when another; it stands upright, so about ten letters. */
    val short: String? = null,
    val tint: androidx.compose.ui.graphics.Color? = null,
    /** Holds nothing but bubbles, for so many places in a row: may share it with others. 0 = keeps a row of its own. */
    val units: Float = 0f,
    /** Without a ground and title. */
    val bare: Boolean = false,
    /** Its sliders stay bars (an editor of its own). */
    val bars: Boolean = false,
    /** The button of the whole group ([GroupEnd]). */
    val end: (@Composable () -> Unit)? = null,
    val content: @Composable ColumnScope.() -> Unit,
)

/** Several [parts] shown together behind one category button ([icon]; [label]: its name). */
class SettingBundle(val label: String, val icon: ImageVector, val parts: List<SettingPart>)

/**
 * The settings of a card in [bundles] (empty ones are left out). Container layout: the category
 * buttons in a row on top ([buttonsRight]: as icons in a column on the right), the picked bundle (remembered under [navKey]) in a box
 * under (beside) them (held, a finger slides over the buttons and picks the one it is on), its parts with small titles when there are several. Foldout layout: every part as its own [SectionBox].
 */
@Composable
fun SettingBundles(navKey: String, bundles: List<SettingBundle>, buttonsRight: Boolean = false, foldable: Boolean = false) {
    val shown = bundles.filter { it.parts.isNotEmpty() }
    if (shown.isEmpty()) return
    val bubbles = SliderLook.bubbles && !foldable && !buttonsRight
    if (!LocalBundleTabs.current) {
        shown.forEach { b -> b.parts.forEach { p -> if (bubbles) SectionBox(p.key, p.title, p.count) { BubbleGroups(listOf(p)) } else SectionBox(p.key, p.title, p.count, content = p.content) } }
        return
    }
    Folds.Init()
    val i = Folds.openIndex(navKey).coerceIn(0, shown.size - 1)
    val parts = shown[i].parts
    val shape = RoundedCornerShape(8.dp)
    val c = MaterialTheme.colorScheme
    // the bar on top and the box under it are one piece: rounded above and below, straight where they meet
    val joined = !buttonsRight && shown.size > 1
    val buttons: @Composable () -> Unit = {
        if (shown.size > 1) Column(Modifier.slidePick(shown.size, i) { Folds.setIndex(navKey, it) }) {
        shown.forEachIndexed { n, b ->
            Box(
                Modifier.size(width = 30.dp, height = 28.dp).drawBehind { if (n == i) drawRect(c.primary, size = Size(2.dp.toPx(), size.height)) }
                    .clickable(onClickLabel = b.label) { Folds.setIndex(navKey, n) },
                contentAlignment = Alignment.Center,
            ) { Icon(b.icon, b.label, Modifier.size(18.dp), tint = if (n == i) c.primary else c.onSurfaceVariant) }
        }
    }
    }
    if (joined) Row(Modifier.fillMaxWidth().padding(top = 2.dp).slidePick(shown.size, i, across = true) { Folds.setIndex(navKey, it) }) {
        shown.forEachIndexed { n, b ->
            val on = n == i
            Row(
                Modifier.weight(1f).height(22.dp).navTab(on, n == 0, c.outlineVariant, c.primary)
                    .clickable(onClickLabel = b.label) { Folds.setIndex(navKey, n) }.padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(b.icon, b.label, Modifier.size(14.dp), tint = if (on) c.primary else c.onSurfaceVariant)
                Text(b.label, Modifier.padding(start = 4.dp), fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) c.primary else c.onSurfaceVariant)
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = if (joined) 0.dp else 2.dp, bottom = 2.dp)) {
    Column(
        Modifier.weight(1f).padding(end = if (shown.size > 1 && buttonsRight) 4.dp else 0.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), if (joined) RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp) else shape)
            .padding(horizontal = if (bubbles) 4.dp else 6.dp, vertical = 4.dp),
    ) {
        if (bubbles) BubbleGroups(parts)
        else parts.forEachIndexed { n, p ->
            // foldable: every part has its title, a tap on it folds the part (open to start with)
            val open = !foldable || Folds.isOpen("part/${p.key}", default = true)
            if (parts.size > 1 || foldable) {
                Text(
                    (if (!foldable) "" else if (open) "▾ " else "▸ ") + p.title.uppercase(), fontSize = 9.5.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.then(if (foldable) Modifier.fillMaxWidth().clickable { Folds.set("part/${p.key}", !open) }.padding(vertical = 4.dp) else Modifier)
                        .padding(start = 2.dp, top = if (n > 0) 6.dp else 0.dp, bottom = 2.dp),
                )
            }
            if (open) PackedColumn(Modifier.fillMaxWidth(), content = p.content)
        }
    }
    if (buttonsRight) buttons()
    }
}

/** How long a finger rests on the category buttons before it slides over them (a quicker swipe scrolls the list). */
private const val SLIDE_HOLD_MS = 180L

/** The button of [count] equally high ones under [y] in a column [height] px high; past the ends: the first / last. */
internal fun buttonAt(y: Float, height: Int, count: Int): Int =
    (y / height.coerceAtLeast(1) * count).toInt().coerceIn(0, (count - 1).coerceAtLeast(0))

/** On a column (or, [across], a row) of [count] equal buttons ([current] picked): held, then moved along them, the finger picks the button it is at, like a slider. */
@Composable
private fun Modifier.slidePick(count: Int, current: Int, across: Boolean = false, onPick: (Int) -> Unit): Modifier {
    val pick by rememberUpdatedState(onPick)
    val cur by rememberUpdatedState(current)
    val haptic = LocalHapticFeedback.current
    return pointerInput(count) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            // null = the time ran out with the finger still down and still
            val left = withTimeoutOrNull(SLIDE_HOLD_MS) {
                while (true) {
                    val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    if (ch == null || !ch.pressed || ch.isConsumed || (ch.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                }
                true
            }
            if (left != null) return@awaitEachGesture
            var at = cur
            fun to(y: Float) {
                val n = buttonAt(y, if (across) size.width else size.height, count)
                if (n != at) { at = n; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); pick(n) }
            }
            to(if (across) down.position.x else down.position.y)
            drag(down.id) { it.consume(); to(if (across) it.position.x else it.position.y) }
        }
    }
}
