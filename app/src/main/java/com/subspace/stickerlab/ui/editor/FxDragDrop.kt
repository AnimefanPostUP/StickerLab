package com.subspace.stickerlab.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/**
 * Dragging an effect from the Effects tab onto another element's row in the small hierarchy
 * ([MiniHierarchy]): the effect being dragged, where the finger is (root coordinates), and where
 * the hierarchy's rows are. The row under the finger that can take the effect is [hover]; a drop
 * there moves the effect to that element ([EditorViewModel.moveModToElement]).
 */
object FxDragDrop {
    /** The element the dragged effect belongs to and the effect (null = no drag). */
    var from by mutableStateOf<String?>(null)
        private set
    var modId by mutableStateOf<String?>(null)
        private set
    /** The finger, in root coordinates. */
    var pos by mutableStateOf<Offset?>(null)

    /** The small hierarchy's rows by element id (root coordinates), and whether each can take the dragged effect. */
    val rows = SnapshotStateMap<String, Rect>()
    /** Which elements can take the dragged effect (set when the drag starts). */
    private var takers: (String) -> Boolean = { false }

    fun start(from: String, modId: String, canTake: (String) -> Boolean) { this.from = from; this.modId = modId; takers = canTake; pos = null }

    /** Ends the drag; the element it was dropped on (null = none: it stays in its own list). */
    fun end(): String? {
        val t = hover
        from = null; modId = null; pos = null; takers = { false }
        return t
    }

    /** The row under the finger that can take the effect (not its own element). */
    val hover: String?
        get() {
            val p = pos ?: return null
            if (modId == null) return null
            val id = rows.entries.firstOrNull { it.value.contains(p) }?.key ?: return null
            return id.takeIf { it != from && takers(it) }
        }

    /** The finger is over the small hierarchy (the effect list does not reorder then). */
    val overRows: Boolean
        get() { val p = pos ?: return false; return rows.values.any { it.contains(p) } }
}
