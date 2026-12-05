package com.subspace.stickerlab.ui.editor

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
fun CameraLensPanel(ui: EditorUi, vm: EditorViewModel) {
    val cam = ui.doc.camera
    val doc = ui.doc
    val changed = !LensSpecs.isDefault(cam.lens)
    Foldout("cameralens", "Lens" + if (changed) " (set)" else "", Icons.Filled.PhotoCamera) {
        LensSpecs.PARAMS.forEach { spec ->
            if (spec.visible?.invoke { cam.lensValue(it) } == false) return@forEach
            val path = Props.lens(cam.id, spec.key)
            ParamControl(spec, Props.number(doc, path) ?: spec.default, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path)
        }
        val lensInfo = (
            if (cam.lensValue("fov") > 0f) {
                "Field of view: every element gets a depth from its place in Layers (the bottom far away, the top near) " +
                    "plus its own Depth (Element tab). Far ones look smaller and move less when the camera moves; " +
                    "the focus depth stays as it is. Backgrounds fill the frame and stay."
            } else {
                "Zoom, scale and roll work on the whole picture about its center; Frame X / Y move the view. " +
                    "Field of view adds fake depth: far elements smaller, near ones bigger, with parallax when the camera moves."
            }
        ) + "\n\n" + if (ui.cameraView) "Previewing through the camera." else "Turn on Camera view (Layers) to see it in the preview."
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.subspace.stickerlab.ui.common.InfoButton(lensInfo)
            Spacer(Modifier.weight(1f))
            if (!ui.cameraView) TextButton(onClick = { vm.setCameraView(true) }) { Text("View", fontSize = 12.sp) }
            if (changed || cam.lensValue("spread") != 0.5f || cam.lensValue("focus") != 0f) {
                TextButton(onClick = { vm.update { d -> d.updateElement(AnimDoc.CAMERA_ID) { it.copy(lens = emptyMap()) } }; vm.commit() }) {
                    Text("Reset", fontSize = 12.sp)
                }
            }
        }
    }
}

/** An element's own depth for the camera's field of view (shown while the camera has one). */
@Composable
fun ElementDepthControl(el: Element, doc: AnimDoc, vm: EditorViewModel) {
    if (el.kind == ElementKind.BACKGROUND || el.kind == ElementKind.CAMERA || el.kind == ElementKind.FOLDER) return
    val cam = doc.camera
    if (!cam.visible || cam.lensValue("fov") <= 0f) return
    val path = Props.transform(el.id, "depth")
    ParamControl(LensSpecs.DEPTH, Props.number(doc, path) ?: 0f, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path)
}
