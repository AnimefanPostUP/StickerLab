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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreHoriz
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
import com.subspace.stickerlab.data.GlobalVariable
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.ValueDriver
import com.subspace.stickerlab.data.VarType
import com.subspace.stickerlab.data.Variables
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.FineWheel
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
 * its options (Fine, Free, Snap, Range: each in its color, with a row of its own while on).
 */
@Composable
internal fun VariableCard(v: GlobalVariable, index: Int, count: Int, doc: AnimDoc, vm: EditorViewModel, t: Float, onColor: ColorOpener) {
    var renaming by remember(v.id) { mutableStateOf(false) }
    var menu by remember(v.id) { mutableStateOf(false) }
    // each variable folds on its own (kept, like the sections)
    Folds.Init()
    val foldKey = "inputs/var/${v.id}"
    val open = Folds.isOpen(foldKey, true)
    val tint = v.type.tint
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val uses = remember(doc, v.id) { Variables.usages(doc, v.id) }
    val number = v.type == VarType.INT || v.type == VarType.FLOAT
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
                    TextBox("Variable name", v.name, tint, Modifier.weight(1f), one = true, focus = focus, onDone = { vm.commit(); renaming = false }) { n ->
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
                Box(Modifier.size(ROW).clickable { menu = true }, contentAlignment = Alignment.Center) { Icon(Icons.Filled.MoreHoriz, "Variable options", Modifier.size(18.dp), tint = quiet) }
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
                                else -> "Not used yet: tap a value › Global › pick \"${v.name}\"."
                            } + " Values bound to it keep their value when it is deleted.",
                            fontSize = 10.sp, lineHeight = 13.sp, color = quiet, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }, columns = 2,
                )
            }
        }
        if (!open) return@Column
        if (number) { NumberRows(v, vm, tint); return@Column }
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

/** A number: min | slider | max | value, then its options and the row of each that is on. */
@Composable
private fun NumberRows(v: GlobalVariable, vm: EditorViewModel, tint: Color) {
    val int = v.type == VarType.INT
    val lo = minOf(v.min, v.max); val hi = maxOf(v.min, v.max).let { if (it <= lo) lo + 1f else it }
    val value = v.number
    val set = { x: Float -> vm.updateVariable(v.id, live = true) { it.copy(value = it.fit(x)) } }
    fun range(a: Float, b: Float, live: Boolean = false) {
        val x = if (int) Math.round(a).toFloat() else a
        val y = if (int) Math.round(b).toFloat() else b
        vm.updateVariable(v.id, live) { it.copy(min = x, max = if (y > x) y else if (int) x + 1f else y) }
    }
    val fineKey = "inputs/var/${v.id}/fine"; val fine = Folds.isOpen(fineKey, false)
    val rangeKey = "inputs/var/${v.id}/range"; val ranging = Folds.isOpen(rangeKey, false)
    /** The option whose explanation shows (held). */
    var told by remember(v.id) { mutableStateOf<String?>(null) }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        // the two ends never pass each other while dragged
        val gap = if (int) 1f else (hi - lo) * 0.01f
        NumberField("Min", v.min, int, if (ranging) RANGE else null, grip = ranging, span = hi - lo, left = true, onDrag = { range(minOf(it, hi - gap), hi, live = true) }, onDone = vm::commit) { range(it, maxOf(v.max, it)) }
        VarSlider(value, lo..hi, tint, if (v.snap) v.step else null, v.free, Modifier.weight(1f), set, vm::commit)
        NumberField("Max", v.max, int, if (ranging) RANGE else null, grip = ranging, span = hi - lo, left = false, onDrag = { range(lo, maxOf(it, lo + gap), live = true) }, onDone = vm::commit) { range(minOf(v.min, it), it) }
        NumberField("Value", value, int, if (value < lo || value > hi) MaterialTheme.colorScheme.error else tint, width = 50.dp) { x -> vm.updateVariable(v.id) { it.copy(value = it.fit(x)) } }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        @Composable
        fun Option(label: String, icon: ImageVector, c: Color, on: Boolean, says: String, onClick: () -> Unit) =
            Option(label, icon, c, on, Modifier.weight(1f), { told = if (told == says) null else says }, onClick)
        Option("Fine", Icons.Filled.Adjust, FINE, fine, "Fine: a wheel that moves the value a tenth as far as the slider.") { Folds.set(fineKey, !fine) }
        Option("Free", Icons.AutoMirrored.Filled.TrendingUp, FREE, v.free, "Free: a drag changes the value by a share of what it is, small numbers a little, big ones a lot, past the range too.") { vm.updateVariable(v.id) { it.copy(free = !it.free) } }
        Option("Snap", Icons.Filled.GridOn, SNAP, v.snap, "Snap: only multiples of the step, also for the values that follow it.") {
            vm.updateVariable(v.id) { x ->
                // a first step that fits its range
                val y = x.copy(snap = !x.snap, step = if (!x.snap && x.step == 0.1f) stepFor(hi - lo, int) else x.step)
                y.copy(value = y.number)
            }
        }
        Option("Range", Icons.Filled.SettingsEthernet, RANGE, ranging, "Range: drag the Min and Max fields sideways, or use the buttons.") { Folds.set(rangeKey, !ranging) }
    }
    told?.let { Text(it, fontSize = 10.sp, lineHeight = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clickable { told = null }) }
    if (fine) FineWheel(value, hi - lo, set, vm::commit, range = lo..hi)
    if (v.snap) OptionRow(SNAP) {
        fun step(x: Float) = vm.updateVariable(v.id) { val y = it.copy(step = if (int) Math.round(x).coerceAtLeast(1).toFloat() else x.coerceAtLeast(0.0001f)); y.copy(value = y.number) }
        Text("Step", fontSize = 10.sp, color = ink(SNAP))
        NumberField("Step", v.step, int, SNAP, width = 42.dp) { step(it) }
        for (x in if (int) listOf(2f, 5f, 10f, 25f, 100f) else listOf(0.01f, 0.05f, 0.1f, 0.25f, 0.5f, 1f)) Quick(show(x, int), "Step " + show(x, int), SNAP, v.step == x) { step(x) }
    }
    if (ranging) OptionRow(RANGE) {
        val span = hi - lo
        fun scaled(k: Float) = if (lo < 0f && hi > 0f) range(lo * k, hi * k) else range(lo, lo + span * k)
        Quick("÷ 2", "Halve the range", RANGE) { scaled(0.5f) }
        Quick("× 2", "Double the range", RANGE) { scaled(2f) }
        if (int) Quick("0…10", "Range 0 to 10", RANGE, lo == 0f && hi == 10f) { range(0f, 10f) }
        else Quick("0…1", "Range 0 to 1", RANGE, lo == 0f && hi == 1f) { range(0f, 1f) }
        Quick("− … +", "Range as far below 0 as above", RANGE, lo == -hi) { val m = maxOf(kotlin.math.abs(lo), kotlin.math.abs(hi)); range(-m, m) }
        Quick("Center", "Range around the value", RANGE) { range(value - span / 2, value + span / 2) }
    }
}

/** The value between its range's ends: a drag goes on from where it is. [step]: its marks. */
@Composable
private fun VarSlider(
    value: Float, range: ClosedFloatingPointRange<Float>, tint: Color, step: Float?, free: Boolean, modifier: Modifier,
    onChange: (Float) -> Unit, onCommit: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val doubleTap = LocalDoubleTapReset.current
    val reset by rememberUpdatedState { onChange(range.start); onCommit() }
    Box(
        modifier.height(ROW).semantics { contentDescription = "Variable slider" }.border(1.dp, lerp(c.outlineVariant, tint, 0.4f))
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
    val ink = if (!on) ink(c) else if (c.luminance() > 0.22f) Color(0xFF17141A) else Color.White
    Row(
        modifier.holdHint(enabled = label == "Fine").height(ROW).background(c.copy(alpha = if (on) 1f else 0.13f)).border(1.dp, c.copy(alpha = if (on) 1f else 0.4f))
            .combinedClickable(onClick = onClick, onLongClick = onHold).semantics { contentDescription = label + if (on) " on" else " off" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        Icon(icon, null, Modifier.size(13.dp), tint = ink)
        Text(label, fontSize = 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = ink, maxLines = 1)
    }
}

/** The row an option that is on brings, washed in its color. */
@Composable
private fun OptionRow(c: Color, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) = Row(
    Modifier.fillMaxWidth().background(c.copy(alpha = 0.1f)).padding(4.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), content = content,
)

@Composable
private fun androidx.compose.foundation.layout.RowScope.Quick(label: String, says: String, c: Color, on: Boolean = false, onClick: () -> Unit) = Box(
    Modifier.weight(1f).height(ROW).then(if (on) Modifier.background(c) else Modifier).border(1.dp, c.copy(alpha = 0.55f)).clickable(onClick = onClick).semantics { contentDescription = says },
    contentAlignment = Alignment.Center,
) {
    Text(label, fontSize = 10.sp, maxLines = 1, softWrap = false, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (!on) ink(c) else if (c.luminance() > 0.22f) Color(0xFF17141A) else Color.White)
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
