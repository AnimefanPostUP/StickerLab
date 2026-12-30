package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.GlobalField
import com.subspace.stickerlab.data.GlobalVariable
import com.subspace.stickerlab.data.LinkKind
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.ValueDriver
import com.subspace.stickerlab.data.VarType
import com.subspace.stickerlab.data.Variables
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.FineWheel
import com.subspace.stickerlab.ui.common.AppIcons
import com.subspace.stickerlab.ui.common.Folds
import com.subspace.stickerlab.ui.common.LocalDoubleTapReset
import com.subspace.stickerlab.ui.common.NumberEntryDialog
import com.subspace.stickerlab.ui.common.holdHint
import com.subspace.stickerlab.ui.common.slideBy
import com.subspace.stickerlab.ui.common.typeAboveKeyboard

/** The color of a kind of variable: its brackets, its tag, its slider. */
private val VarType.tint: Color
    get() = when (this) {
        VarType.TEXT -> Color(0xFFF08A4B)
        VarType.INT -> Color(0xFF2FA79A)
        VarType.FLOAT -> Color(0xFF5B8FF0)
        VarType.CURVE -> Color(0xFFA46BF0)
        VarType.GRADIENT -> Color(0xFFE85A9B)
    }

private val VarType.sign: String
    get() = when (this) { VarType.TEXT -> "T"; VarType.INT -> "#"; VarType.FLOAT -> "0.0"; VarType.CURVE -> "∿"; VarType.GRADIENT -> "▤" }

private val FINE = Color(0xFF26AFC4)
private val FREE = Color(0xFF4FAE62)
private val SNAP = Color(0xFFE79A2B)
private val RANGE = Color(0xFF9A6BEB)

private val ROW = 26.dp

/** [c] as a color to write in: enough contrast on light and dark. */
@Composable
private fun ink(c: Color) = lerp(c, MaterialTheme.colorScheme.onSurface, 0.35f)

/** What to write in on a plate of [c]. */
private fun inkOn(c: Color) = if (c.luminance() > 0.22f) Color(0xFF17141A) else Color.White

/** A sharp plate between square brackets of color [c]. */
private fun Modifier.brackets(c: Color, plate: Color, arm: Dp = 9.dp, line: Dp = 2.dp) = drawBehind {
    drawRect(plate)
    val l = line.toPx(); val a = arm.toPx()
    for (x in floatArrayOf(0f, size.width - l)) drawRect(c, Offset(x, 0f), Size(l, size.height))
    for (x in floatArrayOf(0f, size.width - a)) for (y in floatArrayOf(0f, size.height - l)) drawRect(c, Offset(x, y), Size(a, l))
}

private fun show(x: Float, int: Boolean): String =
    if (int) Math.round(x).toString()
    else (if (kotlin.math.abs(x) < 0.1f) "%.4f" else if (kotlin.math.abs(x) < 100f) "%.3f" else "%.1f").format(java.util.Locale.ROOT, x)
        .trimEnd('0').trimEnd('.').let { if (it == "-0") "0" else it }

/** A round number of about a tenth of [span]: the step to begin with. */
private fun stepFor(span: Float, int: Boolean): Float {
    val s = Math.pow(10.0, Math.floor(Math.log10(span.coerceAtLeast(1e-4f) / 10.0) + 1e-4))
    return if (int) s.toFloat().coerceAtLeast(2f) else java.math.BigDecimal(s).round(java.math.MathContext(3)).toFloat()
}

/**
 * A global variable, in as few rows as it needs: its name, the value (a number between its range's ends),
 * its options (Fine, Free, Snap, Range: each in its color, with a row of its own while on). [line]: all in one row, until its name is tapped.
 */
@Composable
internal fun VariableCard(v: GlobalVariable, index: Int, count: Int, doc: AnimDoc, vm: EditorViewModel, t: Float, line: Boolean, onColor: ColorOpener) {
    var renaming by remember(v.id) { mutableStateOf(false) }
    var menu by remember(v.id) { mutableStateOf(false) }
    // each variable folds on its own (kept, like the sections)
    Folds.Init()
    val foldKey = "inputs/var/${v.id}" + if (line) "/full" else ""
    val open = Folds.isOpen(foldKey, !line)
    val tint = v.type.tint
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val uses = remember(doc, v.id) { Variables.usages(doc, v.id) }
    val number = v.type == VarType.INT || v.type == VarType.FLOAT
    if (line && !open && !renaming) {
        GlobalLine(v.name, tint, { Folds.set(foldKey, true) }) {
            if (number) VariableNumber(v, vm, line = true)
            else if (v.type == VarType.TEXT && '\n' !in v.text) TextBox(v.name.ifBlank { "Text" }, v.text, tint, Modifier.fillMaxWidth(), one = true, onDone = vm::commit) { s -> vm.updateVariable(v.id, live = true) { it.copy(text = s) } }
            else Box(Modifier.fillMaxWidth().height(ROW).clickable { Folds.set(foldKey, true) }, contentAlignment = Alignment.CenterEnd) { Glimpse(v, tint) }
        }
        return
    }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).brackets(tint, MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 7.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                Modifier.weight(1f).height(ROW).clickable(enabled = !renaming) { Folds.set(foldKey, !open) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(if (open) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight, if (open) "Fold" else "Unfold", Modifier.size(18.dp), tint = quiet)
                if (renaming) {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    TextBox("Global name", v.name, tint, Modifier.weight(1f), one = true, focus = focus, onDone = { vm.commit(); renaming = false }) { n ->
                        vm.updateVariable(v.id, live = true) { it.copy(name = n) }
                    }
                } else Text(v.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Text(
                    v.type.sign + " " + v.type.label, fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.SemiBold, color = ink(tint), maxLines = 1,
                    modifier = Modifier.background(tint.copy(alpha = 0.18f)).padding(horizontal = 4.dp, vertical = 1.dp),
                )
                // folded: what it holds
                if (!open && !renaming) Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { Glimpse(v, tint) }
            }
            Text(
                when (uses.size) { 0 -> "not used"; 1 -> "1 use"; else -> "${uses.size} uses" },
                fontSize = 10.sp, color = quiet, maxLines = 1, modifier = Modifier.clickable { menu = true }.padding(vertical = 5.dp),
            )
            Box {
                Box(Modifier.size(ROW).clickable { menu = true }, contentAlignment = Alignment.Center) { Icon(Icons.Filled.MoreHoriz, "Global options", Modifier.size(18.dp), tint = quiet) }
                if (menu) ActionsMenu(
                    listOf(
                        NodeAction("Rename", Icons.Filled.Edit, enabled = !renaming) { renaming = true },
                        NodeAction("Up", Icons.Filled.ArrowUpward, enabled = index > 0) { vm.moveVariable(v.id, -1) },
                        NodeAction("Down", Icons.Filled.ArrowDownward, enabled = index < count - 1) { vm.moveVariable(v.id, 1) },
                        NodeAction("Delete", Icons.Filled.Delete, DANGER) { vm.deleteVariable(v.id) },
                    ),
                    { menu = false }, footer = {
                        Text(
                            if (uses.isNotEmpty()) "Used by: " + uses.joinToString(", ") { Props.label(doc, it) }
                            else when (v.type) {
                                VarType.CURVE -> "Not used yet: open a value's curve (∿) and pick it under Curve."
                                VarType.GRADIENT -> "Not used yet: pick it in a Gradient effect (Gradient › Global) or a particle system's Color (gradient modes)."
                                else -> "Not used yet: tap a value › Pin › pick \"${v.name}\"."
                            } + " Values bound to it keep their value when it is deleted.",
                            fontSize = 10.sp, lineHeight = 13.sp, color = quiet, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }, columns = 2,
                )
            }
        }
        if (!open) return@Column
        if (number) { VariableNumber(v, vm); return@Column }
        when (v.type) {
            VarType.TEXT -> TextBox(v.name.ifBlank { "Text" }, v.text, tint, Modifier.fillMaxWidth(), onDone = vm::commit) { s -> vm.updateVariable(v.id, live = true) { it.copy(text = s) } }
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
            else -> GradientStopsEditor(
                v.id, v.gradient, { st, live -> vm.updateVariable(v.id, live) { it.copy(stops = GlobalVariable.stopsOf(st)) } }, vm::commit,
                colorPath = { i -> Props.varStopColor(v.id, i) },
                title = { i -> "${v.name}: stop ${i + 1}" }, onColor = onColor,
            )
        }
    }
}

/** What a folded variable holds, small. */
@Composable
private fun Glimpse(v: GlobalVariable, tint: Color) {
    when (v.type) {
        VarType.TEXT -> Text(v.text.lineSequence().firstOrNull().orEmpty(), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
        VarType.INT, VarType.FLOAT -> Text(show(v.number, v.type == VarType.INT), fontSize = 12.sp, fontFamily = FontFamily.Monospace, maxLines = 1, color = ink(tint))
        VarType.CURVE -> Box(Modifier.width(64.dp).height(16.dp).drawBehind {
            val n = 32
            fun at(i: Int) = Offset(size.width * i / n, size.height * (1f - v.curve((i / n.toFloat()).coerceAtMost(0.9999f))))
            for (i in 0 until n) drawLine(tint, at(i), at(i + 1), 1.5.dp.toPx())
        })
        VarType.GRADIENT -> Box(Modifier.fillMaxWidth().height(12.dp).background(Brush.horizontalGradient(*v.gradient.sortedBy { it.pos }.map { it.pos to Color(it.color) }.toTypedArray())))
    }
}

/** Variable [v]'s number. */
@Composable
internal fun VariableNumber(v: GlobalVariable, vm: EditorViewModel, line: Boolean = false) {
    val int = v.type == VarType.INT
    val lo = minOf(v.min, v.max); val hi = maxOf(v.min, v.max).let { if (it <= lo) lo + 1f else it }
    NumberRows(
        "inputs/var/${v.id}", "inputs/var/${v.id}/whole", v.number, v.min, v.max, int, v.type.tint, v.free, if (v.snap) v.step else null, rest = lo,
        says = "Snap: only multiples of the step, also for the values that follow it.",
        onValue = { x -> vm.updateVariable(v.id, live = true) { it.copy(value = it.fit(x)) } }, onTyped = { x -> vm.updateVariable(v.id) { it.copy(value = it.fit(x)) } }, onCommit = vm::commit,
        onRange = { a, b, live -> vm.updateVariable(v.id, live) { it.copy(min = a, max = b) } },
        onFree = { vm.updateVariable(v.id) { it.copy(free = !it.free) } },
        onStep = { st -> vm.updateVariable(v.id) { x ->
            // (a first step that fits its range; one of its own is kept while it is off)
            val y = if (st == null) x.copy(snap = false) else x.copy(snap = true, step = if (!x.snap && x.step != 0.1f) x.step else st)
            y.copy(value = y.number)
        } },
        // the range of the value it was made for or that follows it, else a new one's
        usual = vm.usualRange(v).let { (a, b) -> if (a == v.min && b == v.max) null else ({ vm.updateVariable(v.id) { it.copy(min = a, max = b) } }) }, line = line,
    )
}

/**
 * The number at [path] of the project: the same rows as a variable has. [own]: its range here instead of the [spec]'s, [onRange] sets it
 * (null = the usual one again). Following a variable: the variable's.
 */
@Composable
internal fun ValueNumber(key: String, path: String, spec: ParamSpec, own: Pair<Float, Float>?, doc: AnimDoc, vm: EditorViewModel, line: Boolean = false, onRange: (Pair<Float, Float>?, Boolean) -> Unit) {
    Variables.boundTo(doc, path)?.let { v -> VariableNumber(v, vm, line); if (!line) Hint("Of the global \"${v.name}\": all that follow it change too."); return }
    val int = spec.kind == ParamKind.INT
    val lo = own?.first ?: spec.min; val hi = own?.second ?: spec.max
    val step = doc.steps.lastOrNull { it.path == path }?.step
    fun fit(x: Float) = if (step != null) com.subspace.stickerlab.data.Steps.fit(x, step, int, minOf(lo, hi), maxOf(lo, hi)) else if (int) Math.round(x).toFloat() else x
    NumberRows(
        key, "range/$path/whole", Props.number(doc, path) ?: spec.default, lo, hi, int, (if (int) VarType.INT else VarType.FLOAT).tint, path in doc.freeSlides, step, rest = spec.default,
        says = "Snap: the slider goes in multiples of the step, wherever this value has one. A number typed in stays as it is.",
        onValue = { x -> vm.update { Props.setNumber(it, path, fit(x)) } }, onTyped = { vm.setNumber(path, it) }, onCommit = vm::commit,
        onRange = { a, b, live -> onRange(a to b, live) }, onFree = { vm.toggleFreeSlide(path) }, onStep = { vm.setFieldStep(path, it, minOf(lo, hi), maxOf(lo, hi)) },
        usual = if (own == null) null else ({ onRange(null, false) }), line = line,
    )
}

/**
 * A number: its options, min | slider | max | value, then the row of each option that is on. [key]: where it is remembered which are open,
 * [wholeKey]: whether its range goes in whole numbers; [rest]: what a double tap on the slider sets; [step]: null = not in steps;
 * [usual]: sets its usual range again (null = it has it);
 * [line]: only the slider and the value.
 */
@Composable
private fun NumberRows(
    key: String, wholeKey: String, value: Float, min: Float, max: Float, int: Boolean, tint: Color, free: Boolean, step: Float?, rest: Float, says: String,
    onValue: (Float) -> Unit, onTyped: (Float) -> Unit, onCommit: () -> Unit, onRange: (Float, Float, Boolean) -> Unit, onFree: () -> Unit, onStep: (Float?) -> Unit,
    usual: (() -> Unit)? = null, line: Boolean = false,
) {
    Folds.Init()
    val lo = minOf(min, max); val hi = maxOf(min, max).let { if (it <= lo) lo + 1f else it }
    /** The range goes in whole numbers: from the start for whole values. */
    val whole = Folds.isOpen(wholeKey, int)
    fun range(a: Float, b: Float, live: Boolean = false) {
        val x = if (whole) Math.round(a).toFloat() else a
        val y = if (whole) Math.round(b).toFloat() else b
        onRange(x, if (y > x) y else if (whole) x + 1f else y, live)
    }
    val valueTint = if (value < lo || value > hi) MaterialTheme.colorScheme.error else tint
    if (line) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            VarSlider(value, lo..hi, tint, step, free, rest, Modifier.weight(1f), onValue, onCommit)
            NumberField("Value", value, int, valueTint, width = 50.dp) { onTyped(it) }
        }
        return
    }
    val fineKey = "$key/fine"; val fine = Folds.isOpen(fineKey, false)
    val rangeKey = "$key/range"; val ranging = Folds.isOpen(rangeKey, false)
    /** The option whose explanation shows (held). */
    var told by remember(key) { mutableStateOf<String?>(null) }

    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        @Composable
        fun Option(label: String, icon: ImageVector, c: Color, on: Boolean, says: String, onClick: () -> Unit) =
            Option(label, icon, c, on, Modifier.weight(1f), { told = if (told == says) null else says }, onClick)
        Option("Free", Icons.AutoMirrored.Filled.TrendingUp, FREE, free, FREE_SAYS) { onFree() }
        Option("Fine", Icons.Filled.Adjust, FINE, fine, FINE_SAYS) { Folds.set(fineKey, !fine) }
        Option("Range", Icons.Filled.SettingsEthernet, RANGE, ranging, RANGE_SAYS) { Folds.set(rangeKey, !ranging) }
        Option("Snap", AppIcons.Magnet, SNAP, step != null, says) { onStep(if (step != null) null else stepFor(hi - lo, int)) }
        NumberHelp(says)
    }
    told?.let { Text(it, fontSize = 10.sp, lineHeight = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clickable { told = null }) }
    // (with Range on the ends are as wide as the two buttons under each)
    val ends = if (ranging) 58.dp else 40.dp
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        // the two ends never pass each other while dragged
        val gap = if (whole) 1f else (hi - lo) * 0.01f
        NumberField("Min", min, whole, if (ranging) RANGE else null, ends, grip = ranging, span = hi - lo, left = true, onDrag = { range(minOf(it, hi - gap), hi, live = true) }, onDone = onCommit) { range(it, maxOf(max, it)) }
        VarSlider(value, lo..hi, tint, step, free, rest, Modifier.weight(1f), onValue, onCommit)
        NumberField("Max", max, whole, if (ranging) RANGE else null, ends, grip = ranging, span = hi - lo, left = false, onDrag = { range(lo, maxOf(it, lo + gap), live = true) }, onDone = onCommit) { range(minOf(min, it), it) }
        NumberField("Value", value, int, valueTint, width = 50.dp) { onTyped(it) }
    }
    if (ranging) {
        /** [x] and [by] more, without the crumbs of adding decimals. */
        fun plus(x: Float, by: Float) = java.math.BigDecimal(x.toString()).add(java.math.BigDecimal(by.toString())).toFloat()
        val least = if (whole) 1f else 0.1f; val more = if (whole) 5f else 0.5f
        val tools: @Composable RowScope.() -> Unit = {
            fun scaled(k: Float) = if (lo < 0f && hi > 0f) range(lo * k, hi * k) else range(lo, lo + (hi - lo) * k)
            Quick("÷ 2", "Halve the range", RANGE) { scaled(0.5f) }
            Quick("× 2", "Double the range", RANGE) { scaled(2f) }
            Box(
                Modifier.weight(1f).height(ROW).border(1.dp, DANGER.copy(alpha = if (usual != null) 0.7f else 0.25f)).clickable(enabled = usual != null) { usual?.invoke() }.semantics { contentDescription = "Reset the range" },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.RestartAlt, null, Modifier.size(16.dp), tint = DANGER.copy(alpha = if (usual != null) 1f else 0.35f)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.width(ends), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (by in listOf(more, least)) Quick("−" + small(by), "Min lower by " + show(by, whole), RANGE, onHold = { range(minOf(plus(lo, by), plus(hi, -least).coerceAtLeast(lo)), hi) }) { range(plus(lo, -by), hi) }
            }
            if (fine) FineWheel(value, hi - lo, onValue, onCommit, Modifier.weight(1f).height(ROW), range = lo..hi)
            else Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), content = tools)
            Row(Modifier.width(ends), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (by in listOf(least, more)) Quick("+" + small(by), "Max higher by " + show(by, whole), RANGE, onHold = { range(lo, maxOf(plus(hi, -by), plus(lo, least).coerceAtMost(hi))) }) { range(lo, plus(hi, by)) }
            }
            // whether the ends go in whole numbers: only they, not the value
            Row(Modifier.width(50.dp).height(ROW).border(1.dp, RANGE.copy(alpha = 0.55f)).clickable { Folds.set(wholeKey, !whole) }.semantics { contentDescription = if (whole) "Range in whole numbers" else "Range in decimals" }) {
                for ((label, on) in listOf("0.0" to !whole, "1" to whole)) Box(Modifier.weight(1f).height(ROW).background(if (on) RANGE else Color.Transparent), contentAlignment = Alignment.Center) {
                    Text(label, fontSize = 10.sp, maxLines = 1, softWrap = false, fontFamily = FontFamily.Monospace, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) inkOn(RANGE) else ink(RANGE))
                }
            }
        }
        if (fine) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Spacer(Modifier.width(ends))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), content = tools)
            Spacer(Modifier.width(ends + 54.dp))
        }
    } else if (fine) FineWheel(value, hi - lo, onValue, onCommit, range = lo..hi)
    if (step != null) OptionRow(SNAP) {
        fun step(x: Float) = onStep(if (int) Math.round(x).coerceAtLeast(1).toFloat() else x.coerceAtLeast(0.0001f))
        Text("Step", fontSize = 10.sp, color = ink(SNAP))
        NumberField("Step", step, int, SNAP, width = 42.dp) { step(it) }
        for (x in if (int) listOf(2f, 5f, 10f, 25f, 100f) else listOf(0.01f, 0.05f, 0.1f, 0.25f, 0.5f, 1f)) Quick(show(x, int), "Step " + show(x, int), SNAP, step == x) { step(x) }
    }
}

/** [x] as short as it gets: .5 */
private fun small(x: Float) = show(x, false).removePrefix("0")

private const val FREE_SAYS = "Free: a drag changes the value by a share of what it is, small numbers a little, big ones a lot, past the range too."
private const val FINE_SAYS = "Fine: a wheel that moves the value a tenth as far as the slider."
private const val RANGE_SAYS = "Range: where the slider ends. − moves Min down, + moves Max up; hold one for the other way, or drag the Min and Max fields sideways."

/** The ? of a number's options: what each does. */
@Composable
private fun NumberHelp(snap: String) {
    var open by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Box {
        Box(Modifier.size(ROW).border(1.dp, c.outlineVariant).clickable { open = true }.semantics { contentDescription = "What do these do?" }, contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.HelpOutline, null, Modifier.size(16.dp), tint = if (open) c.primary else c.onSurfaceVariant)
        }
        DropdownMenu(open, { open = false }) {
            Column(Modifier.width(300.dp).padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                @Composable
                fun Line(icon: ImageVector?, sign: String, tint: Color, says: String) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.width(26.dp), contentAlignment = Alignment.TopCenter) {
                        if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = ink(tint)) else Text(sign, fontSize = 10.sp, lineHeight = 15.sp, fontFamily = FontFamily.Monospace, color = ink(tint), maxLines = 1, softWrap = false)
                    }
                    Text(says, Modifier.weight(1f), fontSize = 11.sp, lineHeight = 15.sp, color = c.onSurface)
                }
                Line(Icons.AutoMirrored.Filled.TrendingUp, "", FREE, FREE_SAYS)
                Line(Icons.Filled.Adjust, "", FINE, FINE_SAYS)
                Line(Icons.Filled.SettingsEthernet, "", RANGE, RANGE_SAYS)
                Line(null, "0.0|1", RANGE, "The range's ends in decimals (steps of 0.1 and 0.5) or whole numbers (1 and 5). The value itself is not rounded by it.")
                Line(null, "÷×", RANGE, "Half or twice the range.")
                Line(Icons.Filled.RestartAlt, "", DANGER, "The usual range again.")
                Line(AppIcons.Magnet, "", SNAP, snap)
            }
        }
    }
}

/** The value between its range's ends: a drag goes on from where it is. [step]: its marks. */
@Composable
private fun VarSlider(
    value: Float, range: ClosedFloatingPointRange<Float>, tint: Color, step: Float?, free: Boolean, rest: Float, modifier: Modifier,
    onChange: (Float) -> Unit, onCommit: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val doubleTap = LocalDoubleTapReset.current
    val reset by rememberUpdatedState { onChange(rest); onCommit() }
    Box(
        modifier.height(ROW).semantics { contentDescription = "Number slider" }.border(1.dp, lerp(c.outlineVariant, tint, 0.4f))
            .drawBehind {
                val span = range.endInclusive - range.start
                fun x(a: Float) = ((a - range.start) / span).coerceIn(0f, 1f) * size.width
                drawRect(Brush.horizontalGradient(listOf(tint.copy(alpha = 0.06f), tint.copy(alpha = 0.3f))))
                // filled from 0, or from the end next to it
                val z = x(0f); val at = x(value)
                drawRect(tint.copy(alpha = 0.45f), Offset(minOf(z, at), 0f), Size(kotlin.math.abs(at - z), size.height))
                if (step != null && step > 0f && span / step <= 60f) {
                    var k = kotlin.math.ceil(range.start / step - 1e-3f)
                    while (k * step <= range.endInclusive + span * 1e-4f) { drawLine(SNAP, Offset(x(k * step), size.height * 0.62f), Offset(x(k * step), size.height), 1.dp.toPx()); k++ }
                }
                val h = 3.dp.toPx(); val left = (at - h / 2).coerceIn(0f, size.width - h)
                drawRect(c.surface, Offset(left - 1.dp.toPx(), 0f), Size(h + 2.dp.toPx(), size.height))
                drawRect(c.onSurface, Offset(left, 0f), Size(h, size.height))
            }
            .pointerInput(doubleTap) { if (doubleTap) detectTapGestures(onDoubleTap = { reset() }) }
            .slideBy(value, range, onChange, onCommit, free, limited = false),
    )
}

/**
 * A small sharp number: a tap types it. [grip]: dragging it sideways moves it ([onDrag], then [onDone]),
 * by [span] over about 200 dp; [left]: its grip is on that side.
 */
@Composable
private fun NumberField(
    label: String, value: Float, int: Boolean, tint: Color?, width: Dp = 40.dp, grip: Boolean = false, span: Float = 1f, left: Boolean = false,
    onDrag: (Float) -> Unit = {}, onDone: () -> Unit = {}, onValue: (Float) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    var typing by remember { mutableStateOf(false) }
    val cur by rememberUpdatedState(value); val spanNow by rememberUpdatedState(span)
    val drag by rememberUpdatedState(onDrag); val done by rememberUpdatedState(onDone)
    Box(
        Modifier.width(width).height(ROW).semantics { contentDescription = "$label field" }
            .background(c.surface).border(1.dp, tint ?: c.outlineVariant)
            .drawBehind {
                if (!grip) return@drawBehind
                val x = if (left) 3.dp.toPx() else size.width - 9.dp.toPx()
                for (i in 0..2) drawRect(RANGE, Offset(x + i * 2.5.dp.toPx(), size.height * 0.28f), Size(1.dp.toPx(), size.height * 0.44f))
            }
            .then(if (!grip) Modifier else Modifier.pointerInput(Unit) {
                var v = 0f; var per = 0f
                detectHorizontalDragGestures(onDragStart = { v = cur; per = spanNow / 200.dp.toPx() }, onDragEnd = { done() }, onDragCancel = { done() }) { ch, dx ->
                    ch.consume(); v += dx * per
                    // a tidy number: about a hundredth of the range fine
                    val q = Math.pow(10.0, Math.floor(Math.log10((per * 200.dp.toPx()).toDouble().coerceAtLeast(1e-6)) + 1e-4) - 2)
                    drag(java.math.BigDecimal(Math.round(v / q)).multiply(java.math.BigDecimal(q).round(java.math.MathContext(3))).toFloat())
                }
            })
            .clickable { typing = true }.padding(start = if (grip && left) 10.dp else 2.dp, end = if (grip && !left) 10.dp else 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(show(value, int), fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false, textAlign = TextAlign.Center, color = if (tint != null) ink(tint) else c.onSurface)
    }
    if (typing) NumberEntryDialog(label, value) { x -> typing = false; if (x != null) onValue(if (int) Math.round(x).toFloat() else x) }
}

/** An option of a variable in its color [c]: filled while [on]; held: what it does (marked on the first one). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Option(label: String, icon: ImageVector, c: Color, on: Boolean, modifier: Modifier, onHold: () -> Unit, onClick: () -> Unit) {
    val ink = if (on) inkOn(c) else ink(c)
    Row(
        modifier.holdHint(enabled = label == "Free").height(ROW).background(c.copy(alpha = if (on) 1f else 0.13f)).border(1.dp, c.copy(alpha = if (on) 1f else 0.4f))
            .combinedClickable(onClick = onClick, onLongClick = onHold).semantics { contentDescription = label + if (on) " on" else " off" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        Icon(icon, null, Modifier.size(13.dp), tint = ink)
        Text(label, fontSize = 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = ink, maxLines = 1)
    }
}

/** The row an option that is on brings, washed in its color. */
@Composable
private fun OptionRow(c: Color, content: @Composable RowScope.() -> Unit) = Row(
    Modifier.fillMaxWidth().background(c.copy(alpha = 0.1f)).padding(4.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), content = content,
)

/** [onHold]: what holding it does instead. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.Quick(label: String, says: String, c: Color, on: Boolean = false, onHold: (() -> Unit)? = null, onClick: () -> Unit) = Box(
    Modifier.weight(1f).height(ROW).then(if (on) Modifier.background(c) else Modifier).border(1.dp, c.copy(alpha = 0.55f)).combinedClickable(onClick = onClick, onLongClick = onHold).semantics { contentDescription = says },
    contentAlignment = Alignment.Center,
) {
    Text(label, fontSize = 10.sp, maxLines = 1, softWrap = false, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) inkOn(c) else ink(c))
}

/** A text typed in place, one line high until it needs more. */
@Composable
private fun TextBox(
    label: String, text: String, tint: Color, modifier: Modifier = Modifier, one: Boolean = false, focus: FocusRequester? = null,
    onDone: () -> Unit, onText: (String) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    var value by remember { mutableStateOf(text) }
    LaunchedEffect(text) { if (value != text) value = text }
    val type: (String) -> Unit = { value = it; onText(it) }
    var had by remember { mutableStateOf(false) }
    val hasTypingBar = com.subspace.stickerlab.ui.common.LocalTypingHost.current != null
    BasicTextField(
        value, type, singleLine = one, maxLines = if (one) 1 else 6,
        textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp, color = c.onSurface),
        cursorBrush = SolidColor(tint),
        modifier = modifier.heightIn(min = ROW).background(c.surface).border(1.dp, lerp(c.outlineVariant, tint, 0.4f)).padding(horizontal = 7.dp, vertical = 5.dp)
            .then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
            // without a bar above the keyboard to type in: done as it loses the focus
            .onFocusChanged { if (it.isFocused) had = true else if (had && !hasTypingBar) onDone() }
            .typeAboveKeyboard(label, value, type, singleLine = one, onDone = onDone),
    )
}

/** Remembered: every pin and global in one row. */
internal const val GLOBALS_ONE_ROW = "inputs/oneRow"

/** What a global value or a variable holds, to filter by. */
internal enum class GlobalKind(val label: String, val tint: Color) {
    FLOAT("Float", VarType.FLOAT.tint), INT("Int", VarType.INT.tint), CHOICE("Choice", Color(0xFF8C93A8)), TEXT("Text", VarType.TEXT.tint),
    COLOR("Color", Color(0xFFD9B32E)), IMAGE("Image", Color(0xFF4FAE62)), CURVE("Curve", VarType.CURVE.tint), GRADIENT("Gradient", VarType.GRADIENT.tint);

    companion object {
        fun of(t: VarType) = when (t) { VarType.TEXT -> TEXT; VarType.INT -> INT; VarType.FLOAT -> FLOAT; VarType.CURVE -> CURVE; VarType.GRADIENT -> GRADIENT }
        fun of(doc: AnimDoc, path: String) = when (Props.type(path)) {
            Props.Type.NUMBER -> when (Props.spec(doc, path)?.kind) { ParamKind.INT -> INT; ParamKind.BOOL, ParamKind.CHOICE -> CHOICE; else -> FLOAT }
            Props.Type.COLOR -> COLOR
            Props.Type.TEXT -> TEXT
            Props.Type.IMAGE -> IMAGE
            else -> CHOICE
        }
    }
}

/** The search over the globals, the filters (a row of their own, of the kinds [there] are) and the switch to one row each. */
@Composable
internal fun GlobalFilterBar(
    query: String, onQuery: (String) -> Unit, line: Boolean, there: Set<GlobalKind>, kinds: Set<GlobalKind>, onKinds: (Set<GlobalKind>) -> Unit,
    unused: Boolean, onUnused: (Boolean) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary
    val filtered = kinds.isNotEmpty() || unused
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        MenuSearchField(query, onQuery, "Search", Modifier.weight(1f))
        Option("Filter", Icons.Filled.FilterList, accent, filtered, Modifier.width(70.dp), {}) { open = !open }
        Option("One row", Icons.Filled.Reorder, accent, line, Modifier.width(80.dp), {}) { Folds.set(GLOBALS_ONE_ROW, !line) }
    }
    // (what filters stays in sight)
    if (open || filtered) FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (k in GlobalKind.entries) if (k in there || k in kinds) FilterTag(k.label, k.tint, k in kinds) { onKinds(if (k in kinds) kinds - k else kinds + k) }
        FilterTag("Not used", RANGE, unused) { onUnused(!unused) }
        if (filtered) FilterTag("All", MaterialTheme.colorScheme.outline, false) { onKinds(emptySet()); onUnused(false) }
    }
}

@Composable
private fun FilterTag(label: String, c: Color, on: Boolean, onClick: () -> Unit) = Box(
    Modifier.height(ROW).background(c.copy(alpha = if (on) 1f else 0.13f)).border(1.dp, c.copy(alpha = if (on) 1f else 0.4f)).clickable(onClick = onClick)
        .semantics { contentDescription = "Filter $label" + if (on) " on" else " off" }.padding(horizontal = 9.dp),
    contentAlignment = Alignment.Center,
) {
    Text(label, fontSize = 11.sp, maxLines = 1, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (!on) ink(c) else if (c.luminance() > 0.22f) Color(0xFF17141A) else Color.White)
}

/** One global in one row: its [name] (a tap: all of it) and what sets it. */
@Composable
private fun GlobalLine(name: String, tint: Color, onOpen: () -> Unit, content: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(vertical = 1.dp).brackets(tint, MaterialTheme.colorScheme.surfaceContainerHigh, arm = 5.dp).padding(horizontal = 6.dp, vertical = 3.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    Row(Modifier.weight(0.6f).height(ROW).clickable(onClickLabel = "Unfold", onClick = onOpen), verticalAlignment = Alignment.CenterVertically) {
        Text(name, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { content() }
}

/** A pinned value, as a variable's card ([VariableCard]). */
@Composable
internal fun GlobalCard(
    f: GlobalField, index: Int, count: Int, ui: EditorUi, vm: EditorViewModel, line: Boolean,
    imageThumbs: Map<String, ImageBitmap>, onColor: ColorOpener, onImport: MediaImporter,
) {
    val doc = ui.doc
    val path = f.path
    val own = Props.label(doc, path)
    val title = f.label.ifBlank { own }
    val bound = Variables.of(doc, f.variable)
    val link = Links.into(doc, path)
    val kind = GlobalKind.of(doc, path)
    val tint = kind.tint
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    var renaming by remember(f.id) { mutableStateOf(false) }
    var menu by remember(f.id) { mutableStateOf(false) }
    Folds.Init()
    val foldKey = "inputs/field/${f.id}" + if (line) "/full" else ""
    val open = Folds.isOpen(foldKey, !line)

    /** What sets it; [small]: in one row. */
    @Composable
    fun Value(small: Boolean) {
        when (Props.type(path)) {
            Props.Type.NUMBER -> {
                val spec = Props.spec(doc, path) ?: ParamSpec(path.substringAfterLast('/'), "Value", 0f, 1f, 0f)
                if (kind == GlobalKind.CHOICE) ParamControl(
                    if (small) spec.copy(label = "", menu = true) else spec, Props.number(doc, path) ?: spec.default, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path,
                ) else {
                    // its range: one for here, else the one set for its slider, else the usual one
                    val r = doc.ranges.lastOrNull { it.path == path }
                    val range = if (f.min == null && f.max == null && r == null) null else (f.min ?: r?.min ?: spec.min) to (f.max ?: r?.max ?: spec.max)
                    ValueNumber("inputs/field/${f.id}", path, spec, range, doc, vm, small) { x, live ->
                        if (x == null && f.min == null && f.max == null) vm.setFieldRange(path, null, null) else vm.setGlobalRange(f.id, x?.first, x?.second, live)
                    }
                }
            }
            Props.Type.COLOR -> {
                val c = Props.color(doc, path) ?: -1
                Row(
                    Modifier.fillMaxWidth().height(ROW).clickable { onColor(title, path, PATTERN_COLORS) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.weight(1f).height(ROW).background(Color(c)).border(1.dp, MaterialTheme.colorScheme.outlineVariant))
                    Text("#%08X".format(c), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            }
            Props.Type.TEXT -> {
                val text = Props.text(doc, path).orEmpty()
                if (link != null || small && '\n' in text) Text(text.lineSequence().firstOrNull().orEmpty(), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = quiet)
                else TextBox(title, text, tint, Modifier.fillMaxWidth(), one = small, onDone = vm::commit) { t -> vm.update { Props.setText(it, path, t) } }
            }
            Props.Type.IMAGE -> if (small) {
                val now = Props.image(doc, path).orEmpty()
                Row(Modifier.fillMaxWidth().height(ROW).clickable { Folds.set(foldKey, true) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)) {
                    Text(now, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = quiet, modifier = Modifier.weight(1f, fill = false))
                    imageThumbs[now]?.let { androidx.compose.foundation.Image(it, null, Modifier.size(ROW)) }
                }
            } else PicturePicker(
                Props.image(doc, path).orEmpty(), imageThumbs, enabled = link == null || link.kind != LinkKind.IMAGE,
                onPick = { n -> vm.edit { Props.setImage(it, path, n) } },
                onImport = { onImport { n -> vm.edit { Props.setImage(it, path, n) } } },
            )
            else -> Hint("This kind of value cannot be edited here.")
        }
    }

    if (line && !open && !renaming) { GlobalLine(title, tint, { Folds.set(foldKey, true) }) { Value(true) }; return }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).brackets(tint, MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 7.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                Modifier.weight(1f).heightIn(min = ROW).clickable(enabled = !renaming) { Folds.set(foldKey, !open) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(if (open) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight, if (open) "Fold" else "Unfold", Modifier.size(18.dp), tint = quiet)
                if (renaming) {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    TextBox("Name of the pin", f.label.ifBlank { own }, tint, Modifier.weight(1f), one = true, focus = focus, onDone = { vm.commit(); renaming = false }) { vm.renameGlobal(f.id, it) }
                } else Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val more = listOfNotNull(own.takeIf { f.label.isNotBlank() }, bound?.let { "🌐 follows " + it.name }, link?.let { "follows " + Props.label(doc, it.source) })
                    if (more.isNotEmpty()) Text(more.joinToString(" · "), fontSize = 10.sp, lineHeight = 12.sp, color = quiet, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Box {
                Box(Modifier.size(ROW).clickable { menu = true }, contentAlignment = Alignment.Center) { Icon(Icons.Filled.MoreHoriz, "Pin options", Modifier.size(18.dp), tint = quiet) }
                val host = com.subspace.stickerlab.ui.common.LocalPropHost.current
                if (menu) ActionsMenu(
                    listOfNotNull(
                        NodeAction("Rename", Icons.Filled.Edit, enabled = !renaming) { renaming = true },
                        NodeAction("Up", Icons.Filled.ArrowUpward, enabled = index > 0) { vm.moveGlobal(f.id, -1) },
                        NodeAction("Down", Icons.Filled.ArrowDownward, enabled = index < count - 1) { vm.moveGlobal(f.id, 1) },
                        if (host == null) null else NodeAction("Its panel", Icons.Filled.Tune) { host.open(path) },
                        if (host == null || Props.spec(doc, path)?.track != com.subspace.stickerlab.data.TrackHint.ANGLE) null else NodeAction("Turn it", Icons.AutoMirrored.Filled.RotateRight) { host.rotate(path) },
                        NodeAction("Unpin", Icons.Filled.Close, DANGER) { vm.toggleGlobal(path) },
                    ),
                    { menu = false }, columns = 2,
                )
            }
        }
        if (open) Value(false)
    }
}
