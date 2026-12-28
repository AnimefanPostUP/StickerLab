package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * What the frames preview of effect [modId] of [elId] is drawn from: the element alone in the frame with only this effect
 * ([alone]) or with all of its effects. What has no picture of its own (camera, FX Bundle) shows the scene. Null: the effect is gone.
 */
internal fun fxFramesDoc(doc: AnimDoc, elId: String, modId: String, alone: Boolean): AnimDoc? {
    val el = doc.element(elId) ?: return null
    if (el.mod(modId) == null) return null
    val mods = el.mods.mapNotNull { m ->
        when {
            m.id == modId -> m.copy(on = true)
            // (a Panel's pattern is an effect: what the others work on)
            !alone || (el.kind == ElementKind.BACKGROUND && m.type == ModType.BACKGROUND) -> m
            else -> null
        }
    }
    val shown = doc.updateElement(elId) { it.copy(mods = mods, visible = true) }
    val inside = if (el.kind == ElementKind.FX_BUNDLE) emptyList() else doc.elements.filter { it.id != elId && doc.isInside(it.id, elId) }
    return if (el.kind.draws || inside.any { it.kind.draws }) shown.copy(solo = inside.map { it.id }.toSet() + elId) else shown
}

/** The frames shown for [count] tiles of a loop of [frames]: spread evenly, none twice. */
internal fun fxFrameIndices(count: Int, frames: Int): List<Int> {
    val n = count.coerceIn(1, frames.coerceAtLeast(1))
    return List(n) { it * frames.coerceAtLeast(1) / n }
}

/** Under an effect's bar: the effect with its settings as they are, as a square of tiles over the loop. A tap on one goes to that frame. */
@Composable
internal fun FxFrames(doc0: AnimDoc, elId: String, modId: String, prefs: AppSettings, vm: EditorViewModel) {
    val doc = remember(doc0, elId, modId, prefs.fxFramesAlone) { fxFramesDoc(doc0, elId, modId, prefs.fxFramesAlone) } ?: return
    val at = fxFrameIndices(prefs.fxFrameCount, doc.output.frames)
    val pics = remember(at) { mutableStateMapOf<Int, ImageBitmap>() }
    // (the old pictures stay until each is drawn again)
    LaunchedEffect(doc, at) { vm.drawFxFrames(doc, elId, at) { i, p -> if (p == null) pics.remove(i) else pics[i] = p } }
    val cols = ceil(sqrt(at.size.toFloat())).toInt()
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        at.chunked(cols).forEach { row ->
            Row(Modifier.widthIn(max = 360.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                row.forEach { i ->
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(CheckerBrush).clickable(onClickLabel = "Go to this frame") { vm.seek(i) },
                    ) {
                        pics[i]?.let { Image(it, "Frame ${i + 1}", Modifier.fillMaxSize()) }
                        Text(
                            "${i + 1}", fontSize = 9.sp, lineHeight = 11.sp, color = Color.White,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp).background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(3.dp)).padding(horizontal = 3.dp),
                        )
                    }
                }
                repeat(cols - row.size) { Box(Modifier.weight(1f)) }
            }
        }
        CompactSlider(
            "Frames shown", prefs.fxFrameCount.toFloat(), 1f..AppSettings.MAX_FX_FRAMES.toFloat(), AppSettings.DEFAULT_FX_FRAMES.toFloat(),
            { v -> vm.appPrefs.update { it.copy(fxFrames = Math.round(v)) } }, {}, format = "%.0f", whole = true,
        )
        CompactToggle("Only this effect", prefs.fxFramesAlone) { v -> vm.appPrefs.update { it.copy(fxFramesAlone = v) } }
    }
}
