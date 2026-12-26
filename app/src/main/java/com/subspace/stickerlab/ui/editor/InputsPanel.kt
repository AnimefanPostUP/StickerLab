package com.subspace.stickerlab.ui.editor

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
import com.subspace.stickerlab.data.InputVariable
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ValueDriver
import com.subspace.stickerlab.data.VarType
import com.subspace.stickerlab.data.Variables
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.SectionDivider
import com.subspace.stickerlab.data.InputField
import com.subspace.stickerlab.data.LinkKind
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.Props

/**
 * Inputs tab: global input variables (Text, Int, Float, Curve: one value that drives every value
 * bound to it, "global drivers") and the values marked as input fields, in one place, so a scene is
 * reused by changing only these. Mark a value by tapping its number / color / text › "Input field"
 * (and pick or create a variable there); a sticker's picture in Element › Sticker › Picture.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InputsPanel(
    ui: EditorUi,
    vm: EditorViewModel,
    imageThumbs: Map<String, ImageBitmap>,
    onColor: ColorOpener,
    onImport: MediaImporter,
) {
    val doc = ui.doc
    val index by vm.index.collectAsState()
    val t = index / doc.output.frames.coerceAtLeast(1).toFloat()

    // ---- input fields ----
    val fields = doc.inputs.filter { Props.exists(doc, it.path) }
    Foldout("inputs/fields", "Input fields" + if (fields.isEmpty()) "" else " (${fields.size})", Icons.Filled.Edit) {
        if (fields.isEmpty()) {
            Hint(
                "No input fields yet. Tap the value of any slider, color or text (e.g. a caption) and switch on \"Input field\"; " +
                    "for a sticker's picture use Element › Sticker › Picture › Input field. They are then all edited here.",
            )
        }
        fields.forEachIndexed { i, f -> InputRow(f, i, fields.size, ui, vm, imageThumbs, onColor, onImport) }
    }

    // ---- global variables ----
    Foldout("inputs/vars", "Variables" + if (doc.variables.isEmpty()) "" else " (${doc.variables.size})", Icons.Filled.Public) {
        doc.variables.forEachIndexed { i, v -> VariableRow(v, i, doc.variables.size, doc, vm, t, onColor) }
        if (doc.variables.isEmpty()) Hint("No variables yet: add one below.")
    }
    Foldout("inputs/addvar", "Add a variable", Icons.Filled.Add, defaultOpen = false) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            VarType.entries.forEach { type ->
                AssistChip(
                    onClick = { vm.addVariable(type); com.subspace.stickerlab.ui.common.Folds.set("inputs/vars", true) },
                    label = { Text("+ " + type.label, fontSize = 11.sp) }, modifier = Modifier.height(30.dp),
                )
            }
        }
    }
    Foldout("inputs/help", "How inputs and variables work", Icons.Filled.Info, defaultOpen = false) {
        Hint(
            "Input fields: values you change often, collected here (tap a value › Input field). Variables are global inputs: " +
                "bind any number or text to one (tap the value › Input field › pick the variable) and all of them follow it. " +
                "A Curve variable can drive many value curves (∿) at once; a Gradient variable colors many Gradient effects and particle systems.",
        )
        Hint("✎ marks input fields in the other tabs, 🌐 a value that follows a variable. A field driven by a link follows its source.")
    }
}

/** A global variable: name, value editor (range for numbers, the curve for curves) and what uses it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VariableRow(v: InputVariable, index: Int, count: Int, doc: AnimDoc, vm: EditorViewModel, t: Float, onColor: ColorOpener) {
    var renaming by remember(v.id) { mutableStateOf(false) }
    // each variable folds on its own (kept, like the sections)
    com.subspace.stickerlab.ui.common.Folds.Init()
    val foldKey = "inputs/var/${v.id}"
    val open = com.subspace.stickerlab.ui.common.Folds.isOpen(foldKey, true)
    Column(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)).padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (renaming) {
                var text by remember(v.id) { mutableStateOf(v.name) }
                val rename: (String) -> Unit = { text = it; vm.updateVariable(v.id, live = true) { x -> x.copy(name = it) } }
                OutlinedTextField(
                    text, rename, singleLine = true,
                    label = { Text("Name") }, textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f).onFocusChanged { if (!it.isFocused) vm.commit() }
                        .typeAboveKeyboard("Variable name", text, rename, onDone = vm::commit),
                )
            } else {
                Icon(
                    if (open) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                    Modifier.size(20.dp).clickable { com.subspace.stickerlab.ui.common.Folds.set(foldKey, !open) },
                )
                Column(Modifier.weight(1f).clickable { com.subspace.stickerlab.ui.common.Folds.set(foldKey, !open) }) {
                    Text("🌐 " + v.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(v.type.label + if (open) "" else " · " + when (v.type) {
                        VarType.TEXT -> v.text.take(24)
                        VarType.INT -> Math.round(v.value).toString()
                        VarType.FLOAT -> "%.2f".format(v.value)
                        VarType.CURVE -> v.shape.label
                        VarType.GRADIENT -> "${v.stops.size} stops"
                    }, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            MiniButton(Icons.Filled.Edit, "Rename") { if (renaming) vm.commit(); renaming = !renaming }
            MiniButton(Icons.Filled.ArrowUpward, "Up", enabled = index > 0) { vm.moveVariable(v.id, -1) }
            MiniButton(Icons.Filled.ArrowDownward, "Down", enabled = index < count - 1) { vm.moveVariable(v.id, 1) }
            MiniButton(Icons.Filled.Delete, "Delete the variable (bound values keep their value)", tint = DANGER) { vm.deleteVariable(v.id) }
        }
        if (!open) return@Column
        when (v.type) {
            VarType.TEXT -> {
                var value by remember(v.id) { mutableStateOf(v.text) }
                androidx.compose.runtime.LaunchedEffect(v.text) { if (value != v.text) value = v.text }
                val type: (String) -> Unit = { value = it; vm.updateVariable(v.id, live = true) { x -> x.copy(text = it) } }
                OutlinedTextField(
                    value, type,
                    textStyle = MaterialTheme.typography.bodyMedium, maxLines = 6,
                    modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) vm.commit() }
                        .typeAboveKeyboard(v.name.ifBlank { "Text" }, value, type, singleLine = false, onDone = vm::commit),
                )
            }
            VarType.INT, VarType.FLOAT -> {
                val int = v.type == VarType.INT
                val lo = minOf(v.min, v.max); val hi = maxOf(v.min, v.max).let { if (it == lo) lo + 1f else it }
                CompactSlider(
                    "Value", if (v.free) v.value else v.value.coerceIn(lo, hi), lo..hi, lo,
                    { x -> vm.updateVariable(v.id, live = true) { it.copy(value = if (int) Math.round(x).toFloat() else x) } },
                    vm::commit, if (int) "%.0f" else if (v.free && kotlin.math.abs(v.value) < 0.1f) "%.4f" else "%.2f", free = v.free, whole = int,
                )
                // fine adjusting: a wheel that moves the value a tenth as far as the slider would
                val fineKey = "inputs/var/${v.id}/fine"
                val fine = com.subspace.stickerlab.ui.common.Folds.isOpen(fineKey, false)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        fine, { com.subspace.stickerlab.ui.common.Folds.set(fineKey, !fine) },
                        label = { Text("Fine", fontSize = 11.sp) }, modifier = Modifier.height(28.dp),
                    )
                    if (fine) com.subspace.stickerlab.ui.common.FineWheel(
                        v.value, hi - lo,
                        { x -> vm.updateVariable(v.id, live = true) { it.copy(value = if (int) Math.round(x).toFloat() else x) } },
                        vm::commit, Modifier.weight(1f), range = lo..hi,
                    ) else Text("Drag a wheel for 1/10 of the slider's step", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FreeSlideChip(v.free) { vm.updateVariable(v.id) { it.copy(free = !it.free) } }
                    Text("A drag changes it by a share of what it is: small numbers a little, big ones a lot, past the range too", fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RangeRow(v.min, v.max, int) { mn, mx -> vm.updateVariable(v.id) { it.copy(min = mn, max = mx) } }
            }
            VarType.CURVE -> {
                CompactSlider(
                    "Repeats", v.repeats.toFloat(), 1f..8f, 1f,
                    { x -> vm.updateVariable(v.id, live = true) { it.copy(repeats = Math.round(x)) } }, vm::commit, "%.0f× / loop", whole = true,
                )
                ValueCurveGraph(
                    v.points, v.shape, v.repeats, t, "1", "0",
                    onShape = { sh -> vm.updateVariable(v.id) { it.copy(shape = sh) } },
                    loop = v.loop, onLoop = { l -> vm.updateVariable(v.id) { it.copy(loop = l) } },
                ) { pts, live -> vm.updateVariable(v.id, live) { it.copy(points = pts) } }
                com.subspace.stickerlab.ui.common.ChoiceBar(ValueDriver.PRESETS, { v.points == it.second }, { it.first }) { (_, pts) -> vm.updateVariable(v.id) { it.copy(points = pts) } }
            }
            VarType.GRADIENT -> {
                GradientStopsEditor(
                    v.id, v.gradient, { st, live -> vm.updateVariable(v.id, live) { it.copy(stops = InputVariable.stopsOf(st)) } }, vm::commit,
                    colorPath = { i -> com.subspace.stickerlab.data.Props.varStopColor(v.id, i) },
                    title = { i -> "${v.name}: stop ${i + 1}" }, onColor = onColor,
                )
            }
        }
        val uses = Variables.usages(doc, v.id)
        Text(
            if (uses.isEmpty()) {
                if (v.type == VarType.CURVE) "Not used yet: open a value's curve (∿) and pick it under Curve."
                else if (v.type == VarType.GRADIENT) "Not used yet: pick it in a Gradient effect (Gradient › Global) or a particle system's Color (gradient modes)."
                else "Not used yet: tap a value › Input field › pick \"${v.name}\"."
            } else "Used by: " + uses.joinToString(", ") { Props.label(doc, it) },
            fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp, top = 2.dp),
        )
    }
}

/** Switches a number's slider to sliding freely: by a share of the value at the drag's start. */
@Composable
private fun FreeSlideChip(on: Boolean, onToggle: () -> Unit) =
    FilterChip(on, onToggle, label = { Text("⇢ Free slide", fontSize = 11.sp) }, modifier = Modifier.height(28.dp))

/** Min / max of a slider's range as two number fields. */
@Composable
fun RangeRow(min: Float, max: Float, int: Boolean, onChange: (Float, Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Range", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
        NumberBox("Min", min, int, Modifier.weight(1f)) { onChange(it, max) }
        NumberBox("Max", max, int, Modifier.weight(1f)) { onChange(min, it) }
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
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.typeAboveKeyboard(label, text, type, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)),
    )
}

/**
 * Property popup: for an input field (switched on by the popup's Input toggle) numbers and texts
 * pick the global variable the value follows: its own value, an existing variable of its type,
 * or a new named one.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InputBindingSection(path: String, doc: AnimDoc, vm: EditorViewModel) {
    val field = doc.inputs.firstOrNull { it.path == path } ?: return
    Hint("Edited in Resources › Inputs, with the scene's other input fields.")
    val type = Variables.typeFor(doc, path) ?: return
    val bound = Variables.of(doc, field.variable)
    var naming by remember(path) { mutableStateOf(false) }
    Text("Input variable (${type.label})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FilterChip(bound == null, { vm.bindInput(path, null) }, label = { Text("Own value", fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
        doc.variables.filter { it.type == type }.forEach { v ->
            FilterChip(bound?.id == v.id, { vm.bindInput(path, v.id) }, label = { Text("🌐 " + v.name, fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
        }
        FilterChip(naming, { naming = !naming }, label = { Text("+ New variable", fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
    }
    if (naming) NameAndCreate(Variables.freeName(doc, type), "Create") { name -> vm.bindNewVariable(path, name); naming = false }
    if (bound != null) Hint("Follows \"${bound.name}\": changing it here or in Resources › Inputs changes every value bound to it.")
}

@OptIn(ExperimentalLayoutApi::class)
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
    val bound = Variables.of(doc, f.variable)
    var renaming by remember(f.id) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (renaming) {
                var text by remember(f.id) { mutableStateOf(f.label.ifBlank { title }) }
                val rename: (String) -> Unit = { text = it; vm.renameInput(f.id, it) }
                OutlinedTextField(
                    text, rename, singleLine = true,
                    label = { Text("Name") }, textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f).onFocusChanged { if (!it.isFocused) vm.commit() }
                        .typeAboveKeyboard("Input field name", text, rename, onDone = vm::commit),
                )
            } else {
                Column(Modifier.weight(1f).clickable { renaming = true }) {
                    Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (f.label.isNotBlank()) Text(Props.label(doc, path), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (bound != null) Text("🌐 follows " + bound.name, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            MiniButton(Icons.Filled.Edit, "Rename") { if (renaming) vm.commit(); renaming = !renaming }
            MiniButton(Icons.Filled.ArrowUpward, "Up", enabled = index > 0) { vm.moveInput(f.id, -1) }
            MiniButton(Icons.Filled.ArrowDownward, "Down", enabled = index < count - 1) { vm.moveInput(f.id, 1) }
            MiniButton(Icons.Filled.Close, "No longer an input field", tint = DANGER) { vm.toggleInput(path) }
        }
        val link = Links.into(doc, path)
        if (link != null) Hint("Linked: follows " + Props.label(doc, link.source) + ".")
        when (Props.type(path)) {
            Props.Type.NUMBER -> {
                val spec0 = Props.spec(doc, path) ?: ParamSpec(path.substringAfterLast('/'), "Value", 0f, 1f, 0f)
                // the slider's range: the variable's, a custom one, or the value's usual one
                val custom = bound == null && (f.min != null || f.max != null)
                val lo = bound?.min ?: f.min ?: spec0.min
                val hi = (bound?.max ?: f.max ?: spec0.max).let { if (it <= lo) lo + 1f else it }
                val spec = if (spec0.kind == ParamKind.FLOAT || spec0.kind == ParamKind.INT) spec0.copy(min = lo, max = hi, default = spec0.default.coerceIn(lo, hi)) else spec0
                ParamControl(spec, Props.number(doc, path) ?: spec.default, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path, ownRange = !custom && bound == null)
                if (bound == null && (spec0.kind == ParamKind.FLOAT || spec0.kind == ParamKind.INT)) {
                    var open by remember(f.id) { mutableStateOf(custom) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(open, { open = !open }, label = { Text("Slider range", fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
                        FreeSlideChip(path in doc.freeSlides) { vm.toggleFreeSlide(path) }
                        if (custom) TextButton(onClick = { vm.setInputRange(f.id, null, null) }) { Text("Usual range", fontSize = 11.sp) }
                    }
                    if (open) {
                        RangeRow(lo, hi, spec0.kind == ParamKind.INT) { mn, mx -> vm.setInputRange(f.id, mn, mx) }
                        Hint("Usual range: " + (spec0.format ?: "%.2f").format(spec0.min) + " … " + (spec0.format ?: "%.2f").format(spec0.max) + ". The slider here runs over your range instead.")
                    }
                } else if (bound != null) {
                    Hint("The range and Free slide are the variable's (set them above).")
                }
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
                val type: (String) -> Unit = { t -> vm.update { Props.setText(it, path, t) } }
                OutlinedTextField(
                    Props.text(doc, path).orEmpty(), type,
                    textStyle = MaterialTheme.typography.bodyMedium, enabled = link == null,
                    modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) vm.commit() }
                        .typeAboveKeyboard(title, Props.text(doc, path).orEmpty(), type, singleLine = false, onDone = vm::commit),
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
