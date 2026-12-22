package com.subspace.stickerlab.ui.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.painter.Painter
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ModBlend

/** What a blend menu sets, with its [count] of modes: what its previews are drawn from. */
sealed interface BlendTarget {
    val elId: String
    val modId: String
    val count: Int

    /** An element's effect (a Node effect: its Output node's Blend too). */
    data class Fx(override val elId: String, override val modId: String, val modes: List<ModBlend>) : BlendTarget { override val count get() = modes.size }

    /** An effect in an Effect stack node of a Node effect. */
    data class StackFx(override val elId: String, override val modId: String, val node: String, val fxId: String, val modes: List<ModBlend>) : BlendTarget { override val count get() = modes.size }

    /** A node's own Blend setting (Mix): value [key] of the Node effect is the mode's index. */
    data class NodeProp(override val elId: String, override val modId: String, val key: String, override val count: Int) : BlendTarget
}

/** [doc] with [t]'s blend set to its mode [i] (null: what it is of is gone). */
internal fun withBlend(doc: AnimDoc, t: BlendTarget, i: Int): AnimDoc? = when (t) {
    is BlendTarget.Fx -> doc.element(t.elId)?.mod(t.modId)?.let { doc.updateElement(t.elId) { e -> e.updateMod(t.modId) { it.copy(blend = t.modes[i]) } } }
    is BlendTarget.NodeProp -> doc.element(t.elId)?.mod(t.modId)?.let { doc.updateElement(t.elId) { e -> e.updateMod(t.modId) { it.copy(params = it.params + (t.key to i.toFloat())) } } }
    is BlendTarget.StackFx -> doc.element(t.elId)?.mod(t.modId)?.graph?.let { g ->
        val n = g.node(t.node) ?: return null
        if (n.mods.none { it.id == t.fxId }) return null
        doc.updateElement(t.elId) { e -> e.updateMod(t.modId) { it.copy(graph = g.withNodeMods(t.node, n.mods.map { fx -> if (fx.id == t.fxId) fx.copy(blend = t.modes[i]) else fx })) } }
    }
}

/** The view model the blend menus draw their previews with (null: no previews). */
internal val LocalBlendPreviews = compositionLocalOf<EditorViewModel?> { null }

/** A blend menu's previews: the pictures by mode index, whether they show, and their switch (kept in the settings). */
internal class BlendPreviewUi(val previews: Map<Int, Painter>?, val show: Boolean, val setShow: (Boolean) -> Unit)

/** The previews of blend menu [open] for [target]: drawn while it is open and they are switched on. */
@Composable
internal fun blendPreviewUi(open: Boolean, target: BlendTarget): BlendPreviewUi? {
    val vm = LocalBlendPreviews.current ?: return null
    val prefs by vm.appPrefs.settings.collectAsState()
    val show = prefs.blendPreviews
    val ui by vm.ui.collectAsState()
    // the paused frame: playing does not draw them again
    val frame by vm.blendFrame.collectAsState()
    if (open && show) LaunchedEffect(target, ui.doc, prefs.blendPx, frame) { vm.requestBlendPreviews(target) }
    val p by vm.blendPreviews.collectAsState()
    val map = p?.takeIf { it.first == target }?.second
    return BlendPreviewUi(map, show) { v -> vm.appPrefs.update { it.copy(blendPreviews = v) } }
}
