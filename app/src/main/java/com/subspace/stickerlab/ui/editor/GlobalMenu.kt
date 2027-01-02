package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import com.subspace.stickerlab.ui.common.typeAboveKeyboard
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
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.text.input.KeyboardType
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.GlobalVariable
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ValueDriver
import com.subspace.stickerlab.data.VarType
import com.subspace.stickerlab.data.Variables
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.SectionDivider
import com.subspace.stickerlab.data.GlobalField
import com.subspace.stickerlab.data.LinkKind
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.Props

/**
 * Globals tab: the Globals ([GlobalVariable]; Text, Int, Float, Curve: one value that drives every value
 * bound to it) and the Pins ([GlobalField]: values pinned here), in one place, so a scene is
 * reused by changing only these. Pin a value by tapping its number / color / text › "Pin"
 * (and pick or create a variable there); an image's picture in Element › Image › Picture.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalMenu(
    ui: EditorUi,
    vm: EditorViewModel,
    imageThumbs: Map<String, ImageBitmap>,
    onColor: ColorOpener,
    onImport: MediaImporter,
) {
    val doc = ui.doc
    val index by vm.index.collectAsState()
    val t = index / doc.output.frames.coerceAtLeast(1).toFloat()

    val fields = doc.globals.filter { Props.exists(doc, it.path) }
    var query by remember { mutableStateOf("") }
    var kinds by remember { mutableStateOf(emptySet<GlobalKind>()) }
    var unused by remember { mutableStateOf(false) }
    com.subspace.stickerlab.ui.common.Folds.Init()
    val line = com.subspace.stickerlab.ui.common.Folds.isOpen(GLOBALS_ONE_ROW, false)
    if (fields.isNotEmpty() || doc.variables.isNotEmpty()) GlobalFilterBar(
        query, { query = it }, line,
        remember(doc) { (fields.map { GlobalKind.of(doc, it.path) } + doc.variables.map { GlobalKind.of(it.type) }).toSet() }, kinds, { kinds = it }, unused, { unused = it },
    )
    // what the search and the filters leave, each with its place in the whole list
    fun has(vararg texts: String) = query.isBlank() || query.trim().split(' ').all { w -> texts.any { it.contains(w, ignoreCase = true) } }
    val fieldsShown = fields.withIndex().filter { (_, f) ->
        (kinds.isEmpty() || GlobalKind.of(doc, f.path) in kinds) && !unused &&
            has(f.label, Props.label(doc, f.path), Variables.of(doc, f.variable)?.name.orEmpty(), if (Props.type(f.path) == Props.Type.TEXT) Props.text(doc, f.path).orEmpty() else "")
    }
    val varsShown = doc.variables.withIndex().filter { (_, v) ->
        (kinds.isEmpty() || GlobalKind.of(v.type) in kinds) && (!unused || Variables.usages(doc, v.id).isEmpty()) && has(v.name, v.type.label, v.text)
    }
    fun counted(shown: Int, all: Int) = if (all == 0) "" else if (shown == all) " ($all)" else " ($shown of $all)"

    // ---- global values ----
    Foldout("inputs/fields", "Pins" + counted(fieldsShown.size, fields.size), Icons.Filled.PushPin) {
        if (fields.isEmpty()) {
            Hint(
                "Nothing pinned yet. Tap the value of any slider, color or text (e.g. a caption) and switch on \"Pin\"; " +
                    "for an image's picture use Element › Image › Picture › Pin. They are then all edited here.",
            )
        }
        fieldsShown.forEach { (i, f) -> androidx.compose.runtime.key(f.id) { GlobalCard(f, i, fields.size, ui, vm, line, imageThumbs, onColor, onImport) } }
    }

    // ---- global variables ----
    Foldout("inputs/vars", "Globals" + counted(varsShown.size, doc.variables.size), Icons.Filled.Public) {
        varsShown.forEach { (i, v) -> androidx.compose.runtime.key(v.id) { VariableCard(v, i, doc.variables.size, doc, vm, t, line, onColor) } }
        if (doc.variables.isEmpty()) Hint("No globals yet: add one below.")
    }
    Foldout("inputs/addvar", "Add a global", Icons.Filled.Add, defaultOpen = false) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            VarType.entries.forEach { type ->
                AssistChip(
                    onClick = { vm.addVariable(type); com.subspace.stickerlab.ui.common.Folds.set("inputs/vars", true) },
                    label = { Text("+ " + type.label, fontSize = 11.sp) }, modifier = Modifier.height(30.dp),
                )
            }
        }
    }
    Foldout("inputs/help", "How pins and globals work", Icons.Filled.Info, defaultOpen = false) {
        Hint(
            "Pins: settings you change often, collected here (tap a value › Pin). A global is one value for many: " +
                "bind any number or text to one (tap the value › Pin › pick the global) and all of them follow it. " +
                "A Curve global can drive many value curves (∿) at once; a Gradient global colors many Gradient effects and particle systems.",
        )
        Hint("📌 marks pinned values in the other tabs. One driven by a link follows its source.")
    }
}

/** A number typed in; [onValue] gets it when it parses. */
@Composable
fun NumberBox(label: String, value: Float, int: Boolean, modifier: Modifier = Modifier, onValue: (Float) -> Unit) {
    fun show(x: Float) = if (int) Math.round(x).toString() else "%.3f".format(java.util.Locale.US, x).trimEnd('0').trimEnd('.')
    var text by remember { mutableStateOf(show(value)) }
    androidx.compose.runtime.LaunchedEffect(value) { if (text.toFloatOrNull() != value) text = show(value) }
    val type: (String) -> Unit = { s -> text = s; s.replace(',', '.').toFloatOrNull()?.let { x -> onValue(if (int) Math.round(x).toFloat() else x) } }
    OutlinedTextField(
        text, type,
        singleLine = true, label = { Text(label, fontSize = 10.sp) }, textStyle = MaterialTheme.typography.bodySmall,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = androidx.compose.ui.text.input.ImeAction.Done), keyboardActions = com.subspace.stickerlab.ui.common.submitActions(),
        modifier = modifier.typeAboveKeyboard(label, text, type, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)),
    )
}

/**
 * Property panel: for a global value (switched on by the panel's Global chip) numbers and texts
 * pick the global variable the value follows: its own value, an existing variable of its type,
 * or a new named one.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalBindingSection(path: String, doc: AnimDoc, vm: EditorViewModel) {
    val field = doc.globals.firstOrNull { it.path == path } ?: return
    Hint("Edited in Library › Globals too, with the scene's other pins.")
    val type = Variables.typeFor(doc, path) ?: return
    val bound = Variables.of(doc, field.variable)
    var naming by remember(path) { mutableStateOf(false) }
    Text("Follow a global (${type.label})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FilterChip(bound == null, { vm.bindGlobal(path, null) }, label = { Text("Own value", fontSize = 11.sp) }, modifier = Modifier.height(28.dp).toggleMark(bound == null))
        doc.variables.filter { it.type == type }.forEach { v ->
            FilterChip(bound?.id == v.id, { vm.bindGlobal(path, v.id) }, label = { Text("🌐 " + v.name, fontSize = 11.sp) }, modifier = Modifier.height(28.dp).toggleMark(bound?.id == v.id))
        }
        FilterChip(naming, { naming = !naming }, label = { Text("+ New global", fontSize = 11.sp) }, modifier = Modifier.height(28.dp).toggleMark(naming))
    }
    if (naming) NameAndCreate(Variables.freeName(doc, type), "Create") { name -> vm.bindNewVariable(path, name); naming = false }
    if (bound != null) Hint("Follows \"${bound.name}\": changing it here or in Library › Globals changes every value bound to it.")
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
