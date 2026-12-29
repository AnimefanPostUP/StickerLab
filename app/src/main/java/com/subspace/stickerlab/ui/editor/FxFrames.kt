package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle

/**
 * What the preview of effect [modId] of [elId] is drawn from: the element alone in the frame with only this effect
 * ([alone]) or with all of its effects. What has no picture of its own (camera, FX Bundle) shows the scene. Null: the effect is gone.
 */
internal fun fxFramesDoc(doc: AnimDoc, elId: String, modId: String, alone: Boolean): AnimDoc? {
    val el = doc.element(elId) ?: return null
    if (el.mod(modId) == null) return null
    val mods = el.mods.mapNotNull { m ->
        when {
            m.id == modId -> m.copy(on = true)
            // (a Panel's pattern is an effect: what the others work on)
            !alone || (el.kind == ElementKind.BACKGROUND && m.type == EffectType.BACKGROUND) -> m
            else -> null
        }
    }
    val shown = doc.updateElement(elId) { it.copy(mods = mods, visible = true) }
    val inside = if (el.kind == ElementKind.FX_BUNDLE) emptyList() else doc.elements.filter { it.id != elId && doc.isInside(it.id, elId) }
    return if (el.kind.draws || inside.any { it.kind.draws }) shown.copy(solo = inside.map { it.id }.toSet() + elId) else shown
}

/**
 * What the preview of motion [name] of [elId] is drawn from: the element alone in the frame, moving only by it and without its
 * effects ([alone]) or with all of its motions and effects. What has no picture of its own shows the scene. Null: the motion is gone.
 */
internal fun motionFramesDoc(doc: AnimDoc, elId: String, name: String, alone: Boolean): AnimDoc? {
    val el = doc.element(elId) ?: return null
    if (name !in el.motion.components()) return null
    val only = if (alone) (el.motion.components() - name).fold(el.motion) { m, n -> m.removed(n) } else el.motion
    // (a Panel's pattern is an effect: without it there is nothing to see)
    val mods = if (alone) el.mods.filter { el.kind == ElementKind.BACKGROUND && it.type == EffectType.BACKGROUND } else el.mods
    val shown = doc.updateElement(elId) { it.copy(motion = only.switched(name, true).copy(on = true), mods = mods, visible = true) }
    val inside = if (el.kind == ElementKind.FX_BUNDLE) emptyList() else doc.elements.filter { it.id != elId && doc.isInside(it.id, elId) }
    return if (el.kind.draws || inside.any { it.kind.draws }) shown.copy(solo = inside.map { it.id }.toSet() + elId) else shown
}

/** The frames shown by a preview of [count] frames of a loop of [frames]: spread evenly, none twice. */
internal fun fxFrameIndices(count: Int, frames: Int): List<Int> {
    val n = count.coerceIn(1, frames.coerceAtLeast(1))
    return List(n) { it * frames.coerceAtLeast(1) / n }
}

/**
 * In an effect's header: the effect with its settings as they are, playing a few frames of the loop (9 at first). A tap opens it bigger,
 * with how many frames it has and whether the element's other effects are in it. Power save: it stands still.
 */
@Composable
internal fun FxHeaderPreview(doc0: AnimDoc, elId: String, modId: String, title: String, prefs: AppSettings, vm: EditorViewModel, modifier: Modifier = Modifier) {
    val doc = remember(doc0, elId, modId, prefs.fxFramesAlone) { fxFramesDoc(doc0, elId, modId, prefs.fxFramesAlone) } ?: return
    HeaderFrames(doc, elId, title, "Only this effect", prefs, vm, modifier, 44.dp)
}

/** [FxHeaderPreview] for a motion: the element moving by it. */
@Composable
internal fun MotionHeaderPreview(doc0: AnimDoc, elId: String, name: String, title: String, prefs: AppSettings, vm: EditorViewModel, modifier: Modifier = Modifier) {
    val doc = remember(doc0, elId, name, prefs.fxFramesAlone) { motionFramesDoc(doc0, elId, name, prefs.fxFramesAlone) } ?: return
    HeaderFrames(doc, elId, title, "Only this motion", prefs, vm, modifier, 34.dp)
}

@Composable
private fun HeaderFrames(doc: AnimDoc, elId: String, title: String, only: String, prefs: AppSettings, vm: EditorViewModel, modifier: Modifier, size: androidx.compose.ui.unit.Dp) {
    val at = fxFrameIndices(if (prefs.powerSave) 1 else prefs.fxFrameCount, doc.output.frames)
    val pics = remember(at) { mutableStateMapOf<Int, ImageBitmap>() }
    // (the old pictures stay until each is drawn again)
    LaunchedEffect(doc, at) { vm.drawFxFrames(doc, elId, at) { i, p -> if (p == null) pics.remove(i) else pics[i] = p } }
    // the loop's own length, whatever the number of frames
    val tick = remember(at) { mutableIntStateOf(0) }
    val ms = (doc.output.frames * doc.output.frameMs / at.size).toLong().coerceAtLeast(30L)
    if (at.size > 1) LaunchedEffect(at, ms) { while (true) { kotlinx.coroutines.delay(ms); tick.intValue = (tick.intValue + 1) % at.size } }
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        PlayingFrames(at, pics, tick, "Preview of $title", Modifier.size(size).clip(RoundedCornerShape(6.dp)).clickable(onClickLabel = "Bigger, and what it shows") { open = true })
        DropdownMenu(open, { open = false }) {
            Column(Modifier.width(220.dp).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PlayingFrames(at, pics, tick, "$title, bigger", Modifier.size(200.dp).clip(RoundedCornerShape(8.dp)))
                CompactSlider(
                    "Frames", prefs.fxFrameCount.toFloat(), 1f..AppSettings.MAX_FX_FRAMES.toFloat(), AppSettings.DEFAULT_FX_FRAMES.toFloat(),
                    { v -> vm.appPrefs.update { it.copy(fxFrames = Math.round(v)) } }, {}, format = "%.0f", whole = true,
                )
                CompactToggle(only, prefs.fxFramesAlone) { v -> vm.appPrefs.update { it.copy(fxFramesAlone = v) } }
            }
        }
    }
}

/** The frame of [pics] that is due at [tick] (one not drawn yet: the one before it). Only drawn again as it plays, not laid out. */
@Composable
private fun PlayingFrames(at: List<Int>, pics: Map<Int, ImageBitmap>, tick: IntState, label: String, modifier: Modifier) = Canvas(
    modifier.background(CheckerBrush).semantics { contentDescription = label },
) {
    val k = tick.intValue.coerceIn(0, at.lastIndex)
    val p = (at.indices.map { at[(k - it).mod(at.size)] }).firstNotNullOfOrNull { pics[it] } ?: return@Canvas
    drawImage(p, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium)
}
