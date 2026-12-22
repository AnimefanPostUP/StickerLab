package com.subspace.stickerlab.ui.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.ImageBitmap
import com.subspace.stickerlab.data.ModBlend

/** What a blend menu's previews show: an element's effect, or an effect in an Effect stack node of a Node effect. */
internal sealed interface BlendTarget {
    data class Fx(val elId: String, val modId: String) : BlendTarget
    data class StackFx(val elId: String, val modId: String, val node: String, val fxId: String) : BlendTarget
}

/** The view model the blend menus draw their previews with (null: no previews). */
internal val LocalBlendPreviews = compositionLocalOf<EditorViewModel?> { null }

/** A blend menu's previews: the pictures by mode index, whether they show, and their switch (kept in the settings). */
internal class BlendPreviewUi(val previews: Map<Int, ImageBitmap>?, val show: Boolean, val setShow: (Boolean) -> Unit)

/** The previews of blend menu [open] for [target] in [modes]: drawn while it is open and they are switched on. */
@Composable
internal fun blendPreviewUi(open: Boolean, target: BlendTarget, modes: List<ModBlend>): BlendPreviewUi? {
    val vm = LocalBlendPreviews.current ?: return null
    val prefs by vm.appPrefs.settings.collectAsState()
    val show = prefs.blendPreviews
    val ui by vm.ui.collectAsState()
    val index by vm.index.collectAsState()
    if (open && show) LaunchedEffect(target, modes, ui.doc, prefs.blendPx, index) { vm.requestBlendPreviews(target, modes) }
    val p by vm.blendPreviews.collectAsState()
    val map = p?.takeIf { it.first == target }?.second?.let { m -> modes.indices.mapNotNull { i -> m[modes[i]]?.let { i to it } }.toMap() }
    return BlendPreviewUi(map, show) { v -> vm.appPrefs.update { it.copy(blendPreviews = v) } }
}
