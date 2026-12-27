package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import com.subspace.stickerlab.data.Element
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import com.subspace.stickerlab.ui.common.dropSlot
import com.subspace.stickerlab.ui.common.grabbed

/** Cards of a list (effects, motions) reordered by their grip: which one is dragged, how far from its place, how tall each is. */
internal class CardDrag {
    var id by mutableStateOf<String?>(null)
        private set
    private var y by mutableFloatStateOf(0f)
    private val heights = mutableStateMapOf<String, Int>()

    fun start(card: String) { id = card; y = 0f }
    fun end() { id = null; y = 0f }

    /** The finger went [dy] further. */
    fun by(dy: Float) { y += dy }

    /** Past half of the neighbour in [list] (top to bottom, as shown): they swap ([onSwap]: true = one down). */
    fun swap(list: List<String>, onSwap: (down: Boolean) -> Unit) {
        val i = list.indexOf(id ?: return)
        if (i < 0) return
        val down = y > 0f
        val h = heights[list.getOrNull(if (down) i + 1 else i - 1) ?: return] ?: return
        if (h <= 0 || kotlin.math.abs(y) <= h / 2f) return
        onSwap(down)
        y += if (down) -h else h
    }

    /** Around card [card]: it follows the finger, its place in the list stays marked under it. */
    @Composable
    fun card(card: String): Modifier = Modifier.onGloballyPositioned { heights[card] = it.size.height }
        .then(if (id == card) Modifier.zIndex(1f).dropSlot(CARD_SHAPE, CARD_GAP).graphicsLayer { translationY = y; scaleX = 1.02f; scaleY = 1.02f } else Modifier)
        .grabbed(id == card, CARD_SHAPE, vertical = CARD_GAP)
}

/**
 * Card [id] of element [from]'s list: [content] puts the modifier it gets on the card's grip. Dragging that reorders the
 * list ([list]: the cards as shown, top to bottom; [onSwap]: true = one down) or drops the card on another element's row in
 * the small hierarchy ([canTake]). [onDrop]: let go, over that element or null.
 */
@Composable
internal fun DragCard(
    cards: CardDrag, id: String, from: String, list: List<String>, vm: EditorViewModel,
    canTake: (Element) -> Boolean, onSwap: (down: Boolean) -> Unit, onDrop: (to: String?) -> Unit, content: @Composable (grip: Modifier) -> Unit,
) {
    // setting: the grip has to be held a moment first, so a swipe over it scrolls the list instead
    val hold = vm.appPrefs.settings.collectAsState().value.holdToDrag
    val haptic = LocalHapticFeedback.current
    val listNow by rememberUpdatedState(list)
    val take by rememberUpdatedState(canTake); val swap by rememberUpdatedState(onSwap); val drop by rememberUpdatedState(onDrop)
    // where the grip is on the screen: the finger's place for a drop on the small hierarchy
    var gripAt by remember { mutableStateOf(Offset.Zero) }
    // the finger where the drag began (root) and how far it went since (the card moves under it, so not from its position)
    var began by remember { mutableStateOf<Offset?>(null) }
    var gone by remember { mutableStateOf(Offset.Zero) }
    val grip = Modifier.onGloballyPositioned { gripAt = it.positionInRoot() }.pointerInput(id, from, hold) {
        detectHandleDrag(
            holdMs = if (hold) HANDLE_HOLD_MS else 0L,
            onDragStart = {
                cards.start(id); began = null; gone = Offset.Zero
                if (hold) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                FxDragDrop.start(from, id) { to -> vm.ui.value.doc.element(to)?.let { take(it) } == true }
            },
            onDragEnd = { cards.end(); drop(FxDragDrop.end()) },
            onDragCancel = { cards.end(); FxDragDrop.end(); drop(null) },
        ) { change, amount ->
            change.consume()
            val before = FxDragDrop.hover
            val start = began ?: (gripAt + change.position - amount).also { began = it }
            gone += amount
            FxDragDrop.pos = start + gone
            val now = FxDragDrop.hover
            if (now != null && now != before) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            cards.by(amount.y)
            // over the small hierarchy: dropping onto an element, not reordering here
            if (!FxDragDrop.overRows) cards.swap(listNow) { swap(it) }
        }
    }
    Box(cards.card(id)) { content(grip) }
}
