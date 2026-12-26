package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.anim.EffectDrives
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.ui.common.Folds

/**
 * Dragging an effect or a motion by its handle from one stack node to another (effects only to
 * Effect stacks, motions only to Motion stacks): the item being dragged, the finger (root
 * coordinates) and where the stacks' lists are. The list under the finger is [hover]; dropping
 * there moves the item (one undo step).
 */
internal object StackDrag {
    const val FX = "fx"
    const val MOTION = "motion"

    var kind by mutableStateOf<String?>(null)
        private set
    /** The node the item comes from, and the item (an effect's id, a motion's name). */
    var from by mutableStateOf<String?>(null)
        private set
    var item by mutableStateOf<String?>(null)
        private set
    var pos by mutableStateOf<Offset?>(null)

    /** The stacks' lists by node id: where they are and what they take. */
    private val zones = SnapshotStateMap<String, Pair<String, Rect>>()

    fun start(kind: String, from: String, item: String) { this.kind = kind; this.from = from; this.item = item; pos = null }

    /** Ends the drag; the node it was dropped on (null = none). */
    fun end(): String? {
        val t = hover
        kind = null; from = null; item = null; pos = null
        return t
    }

    /** The other stack of the same kind under the finger. */
    val hover: String?
        get() {
            val p = pos ?: return null
            val k = kind ?: return null
            return zones.entries.firstOrNull { it.key != from && it.value.first == k && it.value.second.contains(p) }?.key
        }

    fun zone(node: String, kind: String, bounds: Rect) { zones[node] = kind to bounds }
    fun gone(node: String) { zones.remove(node) }
}

/** Marks a stack's list as a place an item of [kind] can be dropped; outlined while one is over it. */
@Composable
internal fun Modifier.stackDropZone(node: String, kind: String): Modifier {
    DisposableEffect(node) { onDispose { StackDrag.gone(node) } }
    val over = StackDrag.kind == kind && StackDrag.hover == node
    return onGloballyPositioned { StackDrag.zone(node, kind, it.boundsInRoot()) }
        .then(if (over) Modifier.border(2.dp, MaterialTheme.colorScheme.tertiary, androidx.compose.foundation.shape.RoundedCornerShape(8.dp)) else Modifier)
}

/** The drag handle of a stack item: drag it onto another stack of the same kind to move the item there. */
@Composable
internal fun StackDragHandle(kind: String, node: String, item: String, onDrop: (to: String) -> Unit) {
    val haptic = LocalHapticFeedback.current
    var at by remember { mutableStateOf(Offset.Zero) }
    val drop by rememberUpdatedState(onDrop)
    Icon(
        Icons.Filled.DragIndicator, "Drag to another stack", Modifier.size(18.dp)
            .onGloballyPositioned { at = it.positionInRoot() }
            .claimsCanvas()
            .pointerInput(kind, node, item) {
                detectDragGestures(
                    onDragStart = { o -> StackDrag.start(kind, node, item); StackDrag.pos = at + o; haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                    onDragEnd = { StackDrag.end()?.let { drop(it) } },
                    onDragCancel = { StackDrag.end() },
                ) { change, _ -> change.consume(); StackDrag.pos = at + change.position }
            },
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Effect [fxId] of node [from]'s stack moved to the end of node [to]'s stack (its driven values' sockets and wires go with the old place). */
internal fun NodeGraph.movedEffect(from: String, fxId: String, to: String): NodeGraph {
    val fx = node(from)?.mods?.firstOrNull { it.id == fxId } ?: return this
    if (node(to) == null) return this
    val moved = NodeStack.fresh(fx)
    val g = withNodeMods(from, node(from)?.mods.orEmpty().filter { it.id != fxId }).let { g2 ->
        g2.copy(
            nodes = g2.nodes.map { if (it.id == from) it.copy(drive = it.drive.filter { d -> EffectDrives.parse(d)?.mod != fxId }) else it },
            links = g2.links.filter { !(it.to == from && it.input.startsWith("d~${fxId}~")) }
                // the wires from the picture after it go along
                .map { if (it.from == from && it.out == NodeLib.itemOut(fxId)) it.copy(from = to, out = NodeLib.itemOut(moved.id)) else it },
        )
    }
    Folds.set(NodeStack.foldKey(moved), Folds.isOpen(NodeStack.foldKey(fx), default = false))
    return g.withNodeMods(to, g.node(to)?.mods.orEmpty() + moved)
}

/** Motion [name] of node [from]'s stack moved into node [to]'s stack (replacing the same motion there). */
internal fun NodeGraph.movedMotion(from: String, name: String, to: String): NodeGraph {
    val src = node(from)?.motion ?: return this
    val dst = node(to) ?: return this
    if (name !in src.components()) return this
    val fx = src.fx(name)
    val blend = src.blendOf(name)
    return copy(nodes = nodes.map {
        when (it.id) {
            from -> it.copy(motion = src.removed(name))
            to -> it.copy(motion = ((dst.motion ?: com.subspace.stickerlab.data.MotionSettings()).let { m -> if (name in m.components()) m else m.added(name) })
                .withFx(name, fx).let { m -> m.copy(blends = m.blends + (name to blend)) })
            else -> it
        }
    })
}
