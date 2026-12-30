package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.SegmentedCells
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import com.subspace.stickerlab.data.ParamSpec
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.LensSpecs
import com.subspace.stickerlab.data.Props

/** The Camera's Element tab: its lens (zoom, stretch, framing, roll and the fake field of view). */
@Composable
fun CameraMenu(ui: EditorUi, vm: EditorViewModel) {
    val cam = ui.doc.camera
    val doc = ui.doc
    val changed = !LensSpecs.isDefault(cam.lens)
    Foldout("cameralens", "Lens" + if (changed) " (set)" else "", Icons.Filled.PhotoCamera) {
        LensSpecs.PARAMS.forEach { spec ->
            if (spec.visible?.invoke { cam.lensValue(it) } == false) return@forEach
            if (spec.key == "fov") { DepthModeRow(doc, vm); if (cam.lensValue("fov") > 0f) DepthModeControls(doc, vm) } else LensControl(spec, doc, vm)
        }
        val lensInfo = (
            if (cam.lensValue("fov") > 0f) {
                "Field of view: every element gets a depth from its place in Layers (the bottom far away, the top near) " +
                    "plus its own Depth (Element tab). Far ones look smaller and move less when the camera moves; " +
                    "the focus depth stays as it is. Panels always fill the frame; give them their own Depth for parallax layers."
            } else {
                "Zoom, scale and roll work on the whole picture about its center; Frame X / Y move the view. " +
                    "Field of view adds fake depth: far elements smaller, near ones bigger, with parallax when the camera moves."
            }
        ) + "\n\n" + if (ui.cameraView) "Previewing through the camera." else "Turn on Camera view (Layers) to see it in the preview."
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.subspace.stickerlab.ui.common.InfoButton(lensInfo)
            Spacer(Modifier.weight(1f))
            if (!ui.cameraView) TextButton(onClick = { vm.setCameraView(true) }) { Text("View", fontSize = 12.sp) }
            if (changed || cam.lensValue("spread") != 0.5f || cam.lensValue("focus") != 0f || cam.zeroAt != null || LensSpecs.parallax(cam.lens)) {
                TextButton(onClick = { vm.update { d -> d.updateElement(AnimDoc.CAMERA_ID) { it.copy(lens = emptyMap(), zeroAt = null) } }; vm.commit() }) {
                    Text("Reset", fontSize = 12.sp)
                }
            }
        }
    }
}

/** One lens setting, named for the depth mode; the fixed zero depth is hidden while an element gives it. */
@Composable
fun LensControl(spec: ParamSpec, doc: AnimDoc, vm: EditorViewModel) {
    val cam = doc.camera
    if (spec.key == "focus" && doc.element(cam.zeroAt) != null) return
    val shown = if (spec.key == "focus") spec.copy(label = "Zero depth") else spec
    val path = Props.lens(cam.id, spec.key)
    ParamControl(shown, Props.number(doc, path) ?: spec.default, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path)
}

/** What the camera makes of depth: none, depth or parallax; beside it how strong (kept, and gray, while there is none). */
@Composable
fun DepthModeRow(doc: AnimDoc, vm: EditorViewModel) {
    val cam = doc.camera
    val mode = if (cam.visible) LensSpecs.mode(cam.lens) else LensSpecs.DepthMode.NONE
    val on = mode != LensSpecs.DepthMode.NONE
    val key = LensSpecs.strengthKey(doc); val path = Props.lens(cam.id, key)
    val spec = LensSpecs.param(key)!!.copy(label = if (LensSpecs.parallax(cam.lens)) "Strength" else "FOV", default = if (key == "fov") 0.5f else LensSpecs.FULL_DEGREES / 2f)
    val range = com.subspace.stickerlab.ui.common.LocalPropHost.current?.range(path) ?: (spec.min..spec.max)
    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).padding(end = 6.dp)) {
            com.subspace.stickerlab.ui.common.CompactSlider(
                spec.label, Props.number(doc, path) ?: 0f, range, spec.default,
                // (slid down to nothing it stays on)
                { v -> vm.update { d -> Props.setNumber(d, path, v).updateElement(AnimDoc.CAMERA_ID) { it.copy(lens = it.lens + (LensSpecs.OFF to 0f)) } } }, vm::commit, spec.format ?: "%.2f",
                track = trackOf(spec.track), enabled = on, propPath = path.takeIf { on },
            )
        }
        val modes = LensSpecs.DepthMode.entries
        SegmentedCells(modes.size, { modes[it] == mode }, Modifier, equal = false, height = 30.dp, onClick = { i ->
            vm.edit { d -> d.updateElement(AnimDoc.CAMERA_ID) { it.copy(visible = it.visible || i > 0, lens = LensSpecs.withMode(it.lens, modes[i])) } }
            // it only shows through the camera
            if (i > 0) vm.setCameraView(true)
        }) { i, lit -> Text(modes[i].label, fontSize = 11.sp, maxLines = 1, color = if (lit) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** For parallax its way round, and for both what counts as zero depth: a fixed value or an element's depth. */
@Composable
fun DepthModeControls(doc: AnimDoc, vm: EditorViewModel) {
    val cam = doc.camera
    val parallax = LensSpecs.parallax(cam.lens)
    fun edit(change: (Element) -> Element) = vm.edit { d -> d.updateElement(AnimDoc.CAMERA_ID, change) }
    val choices = doc.elements.filter { it.kind != ElementKind.CAMERA && !it.kind.folderLike }
    val chosen = cam.zeroAt?.let { doc.element(it) }
    var open by remember { mutableStateOf(false) }
    @Composable
    fun pair(second: Boolean, labels: List<String>, onSelect: (Int) -> Unit) = SegmentedCells(2, { (it == 1) == second }, Modifier, equal = false, height = 30.dp, onClick = onSelect) { i, on ->
        Text(
            labels[i], fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 88.dp),
            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    // all in one row (beside a mini hierarchy it is scrolled sideways)
    Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
        if (parallax) SegmentedCells(1, { LensSpecs.inverted(cam.lens) }, Modifier.padding(end = 6.dp), equal = false, height = 30.dp, onClick = {
            edit { it.copy(lens = if (LensSpecs.inverted(it.lens)) it.lens - LensSpecs.INVERT else it.lens + (LensSpecs.INVERT to 1f)) }
        }) { _, on ->
            Text("Invert", fontSize = 11.sp, maxLines = 1, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("Zero at", fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp, end = 4.dp))
        Box {
            pair(chosen != null, listOf("Fixed", (chosen?.let { it.name.ifBlank { it.kind.label } } ?: "Element") + " ▾")) { i -> if (i == 0) edit { it.copy(zeroAt = null) } else open = true }
            DropdownMenu(open, { open = false }) {
                choices.forEach { e ->
                    DropdownMenuItem(text = { Text(e.name.ifBlank { e.kind.label }) }, onClick = { open = false; edit { it.copy(zeroAt = e.id) } })
                }
            }
        }
        com.subspace.stickerlab.ui.common.InfoButton(
            "Depth: far elements look smaller and move less with the camera.\n\n" +
                "Parallax: every element keeps its size; only how far it moves with the camera depends on its depth.\n\n" +
                "Invert: the further away an element is, the more it moves; near ones move less.\n\n" +
                "Zero: the depth that keeps its size and moves exactly with the camera, as a fixed value or taken from an element.",
        )
    }
}

/** An element's own depth for the camera's field of view (shown while the camera has one). */
@Composable
fun ElementDepthControl(el: Element, doc: AnimDoc, vm: EditorViewModel) {
    if (el.kind == ElementKind.CAMERA || el.kind.folderLike) return
    val cam = doc.camera
    if (!cam.visible || cam.lensValue("fov") <= 0f) return
    val path = Props.transform(el.id, "depth")
    ParamControl(LensSpecs.DEPTH, Props.number(doc, path) ?: 0f, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path)
}
