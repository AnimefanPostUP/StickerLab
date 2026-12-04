package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.InputField
import com.subspace.stickerlab.data.LinkKind
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.Props

/**
 * Inputs tab: the values marked as input fields, in one place, so a scene is reused by changing
 * only these (a caption, a color, a sticker's picture…). Mark a value by tapping its number /
 * color name › "Input field"; a sticker's picture in Element › Sticker › Picture.
 */
@Composable
fun InputsPanel(
    ui: EditorUi,
    vm: EditorViewModel,
    imageThumbs: Map<String, ImageBitmap>,
    onColor: ColorOpener,
    onImport: MediaImporter,
) {
    val doc = ui.doc
    val fields = doc.inputs.filter { Props.exists(doc, it.path) }
    if (fields.isEmpty()) {
        Hint(
            "No input fields yet. Tap the value of any slider, color or text (e.g. a caption) and switch on \"Input field\"; " +
                "for a sticker's picture use Element › Sticker › Picture › Input field. They are then all edited here.",
        )
        return
    }
    fields.forEachIndexed { i, f -> InputRow(f, i, fields.size, ui, vm, imageThumbs, onColor, onImport) }
    Hint("✎ marks input fields in the other tabs. A field driven by a link follows its source.")
}

@Composable
private fun InputRow(
    f: InputField,
    index: Int,
    count: Int,
    ui: EditorUi,
    vm: EditorViewModel,
    imageThumbs: Map<String, ImageBitmap>,
    onColor: ColorOpener,
    onImport: MediaImporter,
) {
    val doc = ui.doc
    val path = f.path
    val title = f.label.ifBlank { Props.label(doc, path) }
    var renaming by remember(f.id) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (renaming) {
                var text by remember(f.id) { mutableStateOf(f.label.ifBlank { title }) }
                OutlinedTextField(
                    text, { text = it; vm.renameInput(f.id, it) }, singleLine = true,
                    label = { Text("Name") }, textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f).onFocusChanged { if (!it.isFocused) vm.commit() },
                )
            } else {
                Column(Modifier.weight(1f).clickable { renaming = true }) {
                    Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (f.label.isNotBlank()) Text(Props.label(doc, path), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            MiniButton(Icons.Filled.Edit, "Rename") { if (renaming) vm.commit(); renaming = !renaming }
            MiniButton(Icons.Filled.ArrowUpward, "Up", enabled = index > 0) { vm.moveInput(f.id, -1) }
            MiniButton(Icons.Filled.ArrowDownward, "Down", enabled = index < count - 1) { vm.moveInput(f.id, 1) }
            MiniButton(Icons.Filled.Close, "No longer an input field") { vm.toggleInput(path) }
        }
        val link = Links.into(doc, path)
        if (link != null) Hint("Linked: follows " + Props.label(doc, link.source) + ".")
        when (Props.type(path)) {
            Props.Type.NUMBER -> {
                val spec = Props.spec(doc, path) ?: ParamSpec(path.substringAfterLast('/'), "Value", 0f, 1f, 0f)
                ParamControl(spec, Props.number(doc, path) ?: spec.default, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path)
            }
            Props.Type.COLOR -> {
                val c = Props.color(doc, path) ?: -1
                Row(
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable { onColor(title, path, PATTERN_COLORS) }.padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(Color(c)).border(1.dp, Color.Gray, RoundedCornerShape(6.dp)))
                    Spacer(Modifier.width(8.dp))
                    Text("#%08X · tap to change".format(c), fontSize = 12.sp)
                }
            }
            Props.Type.TEXT -> {
                OutlinedTextField(
                    Props.text(doc, path).orEmpty(), { t -> vm.update { Props.setText(it, path, t) } },
                    textStyle = MaterialTheme.typography.bodyMedium, enabled = link == null,
                    modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) vm.commit() },
                )
            }
            Props.Type.IMAGE -> PicturePicker(
                Props.image(doc, path).orEmpty(), imageThumbs, enabled = link == null || link.kind != LinkKind.IMAGE,
                onPick = { n -> vm.edit { Props.setImage(it, path, n) } },
                onImport = { onImport { n -> vm.edit { Props.setImage(it, path, n) } } },
            )
            else -> Hint("This kind of value cannot be edited here.")
        }
    }
}

/** A row of the project's pictures to pick from, and a tile to import a new one. */
@Composable
fun PicturePicker(
    current: String,
    imageThumbs: Map<String, ImageBitmap>,
    enabled: Boolean = true,
    onPick: (String) -> Unit,
    onImport: () -> Unit,
) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        imageThumbs.forEach { (n, img) ->
            val sel = current == n
            Image(
                img, n,
                Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
                    .border(if (sel) 2.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else Color.Gray, RoundedCornerShape(8.dp))
                    .clickable(enabled = enabled && !sel) { onPick(n) },
                contentScale = ContentScale.Fit,
                alpha = if (enabled || sel) 1f else 0.4f,
            )
        }
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                .clickable(enabled = enabled) { onImport() },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Add, "Import a picture") }
    }
}
