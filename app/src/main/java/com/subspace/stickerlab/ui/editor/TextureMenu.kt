package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.subspace.stickerlab.art.ArtDoc
import com.subspace.stickerlab.art.ArtElements
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.ui.art.ArtFxSource
import com.subspace.stickerlab.ui.art.ArtScreenPrefs
import com.subspace.stickerlab.ui.art.ArtStudio
import com.subspace.stickerlab.ui.art.TextureEditor

/* Where the editor and the Texture Editor meet: a Texture's settings, and opening / saving. */

/** The Texture Editor over the editor, on the drawing of element [id]. Leaving it is one undo step here. */
@Composable
fun TextureEditorHost(id: String, ui: EditorUi, vm: EditorViewModel, prefs: AppSettings, onClose: () -> Unit) {
    val el = ui.doc.element(id)
    // (the project is still loading, or the element is gone)
    if (el == null) { if (ui.loaded) LaunchedEffect(Unit) { onClose() }; return }
    val studio: ArtStudio = viewModel()
    LaunchedEffect(id) {
        vm.setPlaying(false)
        ArtElements.withDrawing(el).art?.let { studio.open(id, it, ui.doc.output.seconds) }
    }
    fun keep(d: ArtDoc?) { if (d != null) vm.edit { doc -> doc.updateElement(id) { ArtElements.put(it, d) } } }
    // the app may be ended while it is in the background
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { studio.setPlaying(false); studio.save(::keep) }
    val previews by vm.effectThumbs.collectAsStateWithLifecycle()
    val backgrounds by vm.bgThumbs.collectAsStateWithLifecycle()
    TextureEditor(
        studio, el.name.ifBlank { "Texture" },
        ArtScreenPrefs(
            prefs.boneToolsRight, { v -> vm.appPrefs.update { it.copy(boneToolsRight = v) } },
            prefs.panelHeightDp.coerceIn(AppSettings.MIN_PANEL_HEIGHT, AppSettings.maxPanelHeight(LocalConfiguration.current.screenHeightDp)).dp,
            sidePanelWidth(prefs), prefs.pickerColumns,
        ),
        ArtFxSource(previews, backgrounds, vm::requestEffectThumbs, vm::requestBgThumbs, vm::backgroundMod),
        onDone = { studio.save { d -> keep(d); studio.close(); onClose() } },
    )
}

/** Opens the Texture Editor on an element (null: there is none here). */
internal val LocalTextureEditor = compositionLocalOf<((String) -> Unit)?> { null }

/** The Texture tab: opens the Texture Editor; for one made from a shape, the way back to it. */
@Composable
internal fun TextureMenu(el: Element, vm: EditorViewModel, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(onOpen, Modifier.height(36.dp)) {
            Icon(Icons.Filled.Brush, null, Modifier.size(18.dp))
            Text("  Texture Editor", fontSize = 13.sp)
        }
        if (el.shape.isNotEmpty()) TextButton({ vm.editSel(f = ArtElements::plain) }) { Text("Back to the shape", fontSize = 12.sp) }
    }
    Hint(
        if (el.shape.isNotEmpty()) "Drawn in the Texture Editor, from a shape. Undo brings the drawing back after going back to the shape."
        else "Draw it out of shapes, paths and painted layers, with effects and depth for each part.",
    )
}

/** Under a Shape's settings: makes it a Texture and opens the Texture Editor on it. */
@Composable
internal fun ToTextureButton(el: Element, vm: EditorViewModel, onOpen: () -> Unit) {
    TextButton({ vm.editSel(f = ArtElements::withDrawing); onOpen() }, Modifier.height(36.dp)) {
        Icon(Icons.Filled.Brush, null, Modifier.size(18.dp))
        Text("  Turn into a Texture", fontSize = 13.sp)
    }
    Hint("As a Texture it can be drawn on and built out of several parts in the Texture Editor.")
}
