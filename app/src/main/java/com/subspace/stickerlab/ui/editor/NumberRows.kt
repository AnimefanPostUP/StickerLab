package com.subspace.stickerlab.ui.editor

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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
import com.subspace.stickerlab.data.stepOf
import com.subspace.stickerlab.ui.common.AppIcons
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.FineWheel
import com.subspace.stickerlab.ui.common.Folds
import com.subspace.stickerlab.ui.common.LocalDoubleTapReset
import com.subspace.stickerlab.ui.common.NumberEntryDialog
import com.subspace.stickerlab.ui.common.holdHint
import com.subspace.stickerlab.ui.common.slideBy
import com.subspace.stickerlab.ui.common.typeAboveKeyboard

/** Red for less, green for more, blue for times. */
private val LESS = Color(0xFFE5534B)
private val MORE = FREE_TINT
internal val TIMES_TINT = Color(0xFF3F86E8)

private val ROUND = 9.dp

/** Behind fields, cells and graphs: white in the light theme, in the dark one the gray of the app's other controls. */
@Composable
internal fun fieldPlate(): Color = MaterialTheme.colorScheme.let { if (it.surface.luminance() > 0.5f) it.surface else it.surfaceContainerHighest }

/** The low (left) and the high (right) end of a range. */
private val LOW_TINT = com.subspace.stickerlab.ui.common.LIMIT_LOW
private val HIGH_TINT = com.subspace.stickerlab.ui.common.LIMIT_HIGH

/** Which end of a range its buttons change. */
internal enum class RangeEnd(val says: String) {
    LOW("Min"), HIGH("Max"), /** Both the same way. */ BOTH("Both ends"), /** Both, away from each other or toward each other. */ MIRROR("Range");

    /** [lo] and [hi] with this end [by] more; they never pass each other ([least] apart). */
    fun moved(lo: Float, hi: Float, by: Float, least: Float): Pair<Float, Float> = when (this) {
        LOW -> minOf(plus(lo, by), maxOf(lo, plus(hi, -least))) to hi
        HIGH -> lo to maxOf(plus(hi, by), minOf(hi, plus(lo, least)))
        BOTH -> plus(lo, by) to plus(hi, by)
        MIRROR -> if (hi - lo + 2 * by < least) lo to hi else plus(lo, -by) to plus(hi, by)
    }

    /** Only this end [k] times as large. */
    fun scaled(lo: Float, hi: Float, k: Float, least: Float): Pair<Float, Float> = if (this == LOW) minOf(lo * k, maxOf(lo, hi - least)) to hi else lo to maxOf(hi * k, minOf(hi, lo + least))
}

/** The end of the range [key] picked last (tap on its field; at first the high one), and whether both change together ([RangeKeys.sync]). */
internal class RangeKeys(private val key: String, private val picked: androidx.compose.runtime.MutableState<Boolean>) {
    var high: Boolean by picked
    /** 0 = one end, 1 = both the same way, 2 = both mirrored. */
    private val link get() = Folds.openIndex("$key/link")
    val both get() = link > 0
    val end get() = when (link) { 1 -> RangeEnd.BOTH; 2 -> RangeEnd.MIRROR; else -> if (high) RangeEnd.HIGH else RangeEnd.LOW }
    fun sync() = Folds.setIndex("$key/link", (link + 1) % 3)

    /** The color of an end: its own while it is picked alone, [c] when both change together. */
    fun tint(high: Boolean, c: Color) = if (both) c else if (high) HIGH_TINT else LOW_TINT

    /** The color of what changes the picked end. */
    fun tint(c: Color) = tint(high, c)
    fun has(high: Boolean) = both || high == this.high
}

@Composable
internal fun rangeKeys(key: String): RangeKeys { val picked = remember(key) { mutableStateOf(true) }; return remember(key) { RangeKeys(key, picked) } }
/** The column at the right: small switches, the value, how it counts. */
internal val VALUE_WIDTH = 66.dp
private val SMALL = 10.sp

/** Variable [v]'s number. */
@Composable
internal fun VariableNumber(v: GlobalVariable, vm: EditorViewModel, line: Boolean = false, help: Boolean = true, below: Boolean = false, only: List<String>? = null) {
    val int = v.isWhole
    val lo = minOf(v.min, v.max)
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
        onWhole = if (v.type == VarType.INT) null else ({ vm.updateVariable(v.id) { x -> x.copy(whole = !x.whole).let { it.copy(value = it.number) } } }), help = help, below = below, only = only,
    )
}

/**
 * The number at [path] of the project: the same rows as a variable has. [own]: its range here instead of the [spec]'s, [onRange] sets it
 * (null = the usual one again). Following a variable: the variable's.
 */
@Composable
internal fun ValueNumber(
    key: String, path: String, spec: ParamSpec, own: Pair<Float, Float>?, doc: AnimDoc, vm: EditorViewModel, line: Boolean = false, help: Boolean = true, below: Boolean = false, note: String = "", only: List<String>? = null,
    onRange: (Pair<Float, Float>?, Boolean) -> Unit,
) {
    Variables.boundTo(doc, path)?.let { v -> VariableNumber(v, vm, line, help, below, only); if (!line && only == null) Hint("Of the global \"${v.name}\": all that follow it change too."); return }
    val int = spec.kind == ParamKind.INT || path in doc.wholes
    val lo = own?.first ?: spec.min; val hi = own?.second ?: spec.max
    val step = if (doc.steps.any { it.path == path }) doc.stepOf(path) else null
    fun fit(x: Float) = if (step != null) com.subspace.stickerlab.data.Steps.fit(x, step, int, minOf(lo, hi), maxOf(lo, hi)) else if (int) Math.round(x).toFloat() else x
    NumberRows(
        key, "range/$path/whole", Props.number(doc, path) ?: spec.default, lo, hi, int, (if (int) VarType.INT else VarType.FLOAT).tint, path in doc.freeSlides, step, rest = spec.default,
        says = "Snap: the slider goes in multiples of the step, wherever this value has one. A number typed in stays as it is.",
        onValue = { x -> vm.update { Props.setNumber(it, path, fit(x)) } }, onTyped = { vm.setNumber(path, it) }, onCommit = vm::commit,
        onRange = { a, b, live -> onRange(a to b, live) }, onFree = { vm.toggleFreeSlide(path) }, onStep = { vm.setFieldStep(path, it, minOf(lo, hi), maxOf(lo, hi)) },
        usual = if (own == null) null else ({ onRange(null, false) }), line = line,
        onWhole = if (spec.kind == ParamKind.INT) null else ({ vm.setWhole(path, path !in doc.wholes) }), help = help, below = below, note = note, only = only,
    )
}

/**
 * A number: its options, min | slider | max | value, then what each option that is on brings. [key]: where it is remembered which are open,
 * [wholeKey]: whether its range goes in whole numbers; [rest]: what a double tap on the slider sets; [step]: null = not in steps;
 * [usual]: sets its usual range again (null = it has it); [onWhole]: holds it to whole numbers or no more (null = it only is one);
 * [line]: only the slider and the value; [only]: only these of its [com.subspace.stickerlab.data.MenuParts], for under its slider in a menu; [below]: the row under the value also shows without Range ([note] beside it).
 */
@Composable
private fun NumberRows(
    key: String, wholeKey: String, value: Float, min: Float, max: Float, int: Boolean, tint: Color, free: Boolean, step: Float?, rest: Float, says: String,
    onValue: (Float) -> Unit, onTyped: (Float) -> Unit, onCommit: () -> Unit, onRange: (Float, Float, Boolean) -> Unit, onFree: () -> Unit, onStep: (Float?) -> Unit,
    usual: (() -> Unit)? = null, line: Boolean = false, onWhole: (() -> Unit)? = null, help: Boolean = true, below: Boolean = false, note: String = "", only: List<String>? = null,
) {
    Folds.Init()
    val lo = minOf(min, max); val hi = maxOf(min, max).let { if (it <= lo) lo + 1f else it }
    /** The range goes in whole numbers: always for whole values. */
    val whole = int || Folds.isOpen(wholeKey, false)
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
    val gap = if (whole) 1f else (hi - lo) * 0.01f
    val scale: (Float) -> Unit = { k -> if (lo < 0f && hi > 0f) range(lo * k, hi * k) else range(lo, lo + (hi - lo) * k) }
    val keys = rangeKeys("$key/ends")
    if (only != null) {
        if (com.subspace.stickerlab.data.MenuParts.RANGE in only) RangeLine(
            "Min" to "Max", RANGE_TINT, lo, hi, whole, keys, { a, b -> range(a, b) }, scale, usual,
            { x, high -> if (high) range(lo, maxOf(x, lo + gap), live = true) else range(minOf(x, hi - gap), hi, live = true) }, onCommit,
        )
        if (com.subspace.stickerlab.data.MenuParts.SNAP in only) SnapRow(step, int, off = true, onStep = onStep)
        return
    }
    val fineKey = "$key/fine"; val fine = Folds.isOpen(fineKey, false)
    val rangeKey = "$key/range"; val ranging = Folds.isOpen(rangeKey, false)
    /** The option whose explanation shows (held). */
    var told by remember(key) { mutableStateOf<String?>(null) }

    Column {
        SwitchRow(fine, { Folds.set(fineKey, !fine) }) {
            fun tell(says: String) { told = if (told == says) null else says }
            Joined(Modifier.weight(1f)) {
                Cell("Free", Icons.AutoMirrored.Filled.TrendingUp, FREE_TINT, free, { tell(FREE_SAYS) }) { onFree() }
                Cell("Range", Icons.Filled.SettingsEthernet, RANGE_TINT, ranging, { tell(RANGE_SAYS) }) { Folds.set(rangeKey, !ranging) }
                Cell("Snap", AppIcons.Magnet, SNAP_TINT, step != null, { tell(says) }) { onStep(if (step != null) null else stepFor(hi - lo, int)) }
            }
            if (help) NumberHelp(says)
        }
        val under = ranging || below
        // (with Range on the ends are as wide as the two buttons under each)
        val ends = if (ranging) 58.dp else 40.dp
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            // the two ends never pass each other while dragged
            NumberField("Min", min, whole, if (ranging) keys.tint(false, RANGE_TINT) else null, ends, grip = ranging, span = hi - lo, left = true, flat = ranging, bracket = true, picked = if (ranging) keys.has(false) else null, onPick = { keys.high = false }, onDrag = { range(minOf(it, hi - gap), hi, live = true) }, onDone = onCommit) { range(it, maxOf(max, it)) }
            if (fine) FineSlider(value, lo..hi, onValue, onCommit, Modifier.weight(1f))
            else VarSlider(value, lo..hi, tint, step, free, rest, Modifier.weight(1f), onValue, onCommit)
            NumberField("Max", max, whole, if (ranging) keys.tint(true, RANGE_TINT) else null, ends, grip = ranging, span = hi - lo, left = false, flat = ranging, bracket = true, picked = if (ranging) keys.has(true) else null, onPick = { keys.high = true }, onDrag = { range(lo, maxOf(it, lo + gap), live = true) }, onDone = onCommit) { range(minOf(min, it), it) }
            ValueBox(value, int, valueTint, under) { onTyped(it) }
        }
        if (ranging) RangeButtons(
            ends, RANGE_TINT, lo, hi, whole, keys, { a, b -> range(a, b) },
            scale, usual, if (int) null else ({ Folds.set(wholeKey, !whole) }),
        ) { WholeTab(int, onWhole) }
        else if (below) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(note, Modifier.weight(1f).padding(start = 4.dp), fontSize = SMALL, lineHeight = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
            WholeTab(int, onWhole)
        }
    }
    told?.let { Text(it, fontSize = 10.sp, lineHeight = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clickable { told = null }) }
    if (step != null) SnapRow(step, int, onStep = onStep)
}

/** The steps the slider goes in; [off]: a tap on the one that is set switches them off. */
@Composable
private fun SnapRow(step: Float?, int: Boolean, off: Boolean = false, onStep: (Float?) -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(ROUND)).background(SNAP_TINT.copy(alpha = 0.1f)).padding(4.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
) {
    fun step(x: Float) = onStep(if (int) Math.round(x).coerceAtLeast(1).toFloat() else x.coerceAtLeast(0.0001f))
    Text("Step", fontSize = 10.sp, color = cardInk(SNAP_TINT))
    if (step != null) NumberField("Step", step, int, SNAP_TINT, width = 42.dp) { step(it) }
    Joined(Modifier.weight(1f), CARD_ROW) {
        for (x in if (int) listOf(2f, 5f, 10f, 25f, 100f) else listOf(0.01f, 0.05f, 0.1f, 0.25f, 0.5f, 1f)) Cell(numberText(x, int), null, SNAP_TINT, step == x, says = "Step " + numberText(x, int)) { if (off && step == x) onStep(null) else step(x) }
    }
}

/** Cells hanging together in one rounded bar. */
@Composable
internal fun Joined(modifier: Modifier, height: Dp = 28.dp, content: @Composable RowScope.() -> Unit) {
    val shape = RoundedCornerShape(ROUND); val c = MaterialTheme.colorScheme
    Row(modifier.height(height).clip(shape).background(fieldPlate()).border(1.dp, c.outlineVariant, shape), content = content)
}

/** One of a [Joined] bar in its color [c]: filled while [on]; [quiet]: no wash of its color while it is off. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RowScope.Cell(label: String, icon: ImageVector?, c: Color, on: Boolean, onHold: (() -> Unit)? = null, says: String = label + if (on) " on" else " off", quiet: Boolean = false, weight: Float = 1f, onClick: () -> Unit) {
    val ink = if (on) cardInkOn(c) else if (quiet) MaterialTheme.colorScheme.onSurface else cardInk(c)
    val line = MaterialTheme.colorScheme.outlineVariant
    Row(
        Modifier.weight(weight).then(if (onHold != null) Modifier.holdHint(enabled = label == "Free") else Modifier).fillMaxHeight().background(if (on) c else if (quiet) Color.Transparent else c.copy(alpha = 0.13f))
            .drawBehind { drawLine(line, Offset(size.width, 0f), Offset(size.width, size.height), 1.dp.toPx()) }
            .combinedClickable(onClick = onClick, onLongClick = onHold).semantics { contentDescription = says },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(13.dp), tint = ink)
        Text(label, fontSize = if (icon == null) SMALL else 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * The options of a number, and at its end what stands on the value as one block with it: the switch of the fine wheel, and of the
 * curve ([curve]: whether it shows; null = there is none) in color [curveTint].
 */
@Composable
internal fun SwitchRow(fine: Boolean, onFine: () -> Unit, curve: Boolean? = null, curveTint: Color = RANGE_TINT, onCurve: () -> Unit = {}, content: @Composable RowScope.() -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), content = content)
    val shape = RoundedCornerShape(topStart = ROUND, topEnd = ROUND); val c = MaterialTheme.colorScheme
    Row(Modifier.width(VALUE_WIDTH).height(33.dp).clip(shape).background(fieldPlate()).border(1.dp, c.outlineVariant, shape)) {
        LightSwitch(Icons.Filled.Adjust, if (fine) "Fine on" else "Fine off", FINE_TINT, fine, onFine)
        if (curve != null) LightSwitch(AppIcons.Wave, if (curve) "Hide the curve" else "Show the curve", curveTint, curve, onCurve)
    }
}

/** An icon with a small light under it that is lit while [on]. */
@Composable
private fun RowScope.LightSwitch(icon: ImageVector, says: String, c: Color, on: Boolean, onClick: () -> Unit) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.weight(1f).fillMaxHeight().clickable(onClick = onClick).semantics { contentDescription = says },
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = if (on) cardInk(c) else quiet.copy(alpha = 0.75f))
        Box(Modifier.size(5.dp).background(if (on) c else quiet.copy(alpha = 0.3f), CircleShape))
    }
}

/** The value itself, over a thin double line in its color; tapped: typed. [joined]: something hangs under it. [onTyped] null = it only shows. */
@Composable
internal fun ValueBox(value: Float, int: Boolean, tint: Color, joined: Boolean, onTyped: ((Float) -> Unit)?) {
    var typing by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme; val text = numberText(value, int); val ink = cardInk(tint)
    val shape = RoundedCornerShape(bottomStart = if (joined) 0.dp else ROUND, bottomEnd = if (joined) 0.dp else ROUND)
    Box(
        Modifier.width(VALUE_WIDTH).height(CARD_ROW).clip(shape).background(fieldPlate()).border(1.dp, c.outlineVariant, shape)
            .drawBehind {
                val half = size.width * 0.33f; val w = 1.dp.toPx()
                for (up in 4..6 step 2) drawLine(ink, Offset(size.width / 2 - half, size.height - up.dp.toPx()), Offset(size.width / 2 + half, size.height - up.dp.toPx()), w)
            }
            .clickable(enabled = onTyped != null) { typing = true }.semantics { contentDescription = "Value field" }.padding(bottom = 6.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = if (text.length > 7) 10.sp else 13.sp, lineHeight = 14.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, color = ink) }
    if (typing) NumberEntryDialog("Value", value) { x -> typing = false; if (x != null) onTyped?.invoke(if (int) Math.round(x).toFloat() else x) }
}

/** Hanging on the value: whether it is held to whole numbers (1) or takes decimals (.0). [onClick] null = it only is whole. */
@Composable
internal fun WholeTab(whole: Boolean, onClick: (() -> Unit)?) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(bottomStart = ROUND, bottomEnd = ROUND)
    Box(
        Modifier.width(VALUE_WIDTH / 2).height(CARD_ROW - 2.dp).clip(shape).background(fieldPlate()).border(1.dp, c.outlineVariant, shape)
            .clickable(enabled = onClick != null) { onClick?.invoke() }.semantics { contentDescription = if (whole) "Value in whole numbers" else "Value in decimals" },
        contentAlignment = Alignment.Center,
    ) { Text(if (whole) "1" else ".0", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = cardInk(TIMES_TINT).copy(alpha = if (onClick != null) 1f else 0.45f)) }
}

/** As the buttons at the edges of the preview: strongest where it hangs, gone at the other side. */
private fun Modifier.hang(c: Color) = background(Brush.verticalGradient(0f to c.copy(alpha = 0.42f), 0.5f to c.copy(alpha = 0.2f), 1f to c.copy(alpha = 0f)))

/** One button in a fade: only its label, in its color. */
@Composable
private fun RowScope.HangKey(label: String, says: String, c: Color, onClick: () -> Unit) = Box(
    Modifier.weight(1f).fillMaxHeight().clickable(onClick = onClick).semantics { contentDescription = says }, contentAlignment = Alignment.Center,
) { Text(label, fontSize = SMALL, maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold, color = cardInk(c)) }

/** [x] and [by] more, without the crumbs of adding decimals. */
private fun plus(x: Float, by: Float) = java.math.BigDecimal(x.toString()).add(java.math.BigDecimal(by.toString())).toFloat()
private fun small(x: Float) = numberText(x, false).removePrefix("0")
private fun leastBy(whole: Boolean) = if (whole) 1f else 0.1f
private fun moreBy(whole: Boolean) = if (whole) 5f else 0.5f

/** − : lowers the picked end of a range (both with [RangeKeys.both]). */
@Composable
private fun RowScope.LessKeys(lo: Float, hi: Float, whole: Boolean, keys: RangeKeys, onRange: (Float, Float) -> Unit) {
    for (by in listOf(moreBy(whole), leastBy(whole))) HangKey("−" + small(by), keys.end.says + " lower by " + numberText(by, whole), LESS) { keys.end.moved(lo, hi, -by, leastBy(whole)).let { (a, b) -> onRange(a, b) } }
}

/** + : raises it. */
@Composable
private fun RowScope.MoreKeys(lo: Float, hi: Float, whole: Boolean, keys: RangeKeys, onRange: (Float, Float) -> Unit) {
    for (by in listOf(leastBy(whole), moreBy(whole))) HangKey("+" + small(by), keys.end.says + " higher by " + numberText(by, whole), MORE) { keys.end.moved(lo, hi, by, leastBy(whole)).let { (a, b) -> onRange(a, b) } }
}

/** ÷2, ×2 of the picked end ([onScale]: of the whole range, with both), the switch for both, and the range's reset. */
@Composable
private fun RowScope.ScaleKeys(lo: Float, hi: Float, whole: Boolean, keys: RangeKeys, onRange: (Float, Float) -> Unit, onScale: (Float) -> Unit, usual: (() -> Unit)?) {
    val what = if (keys.both) "the range" else keys.end.says
    fun by(k: Float) = if (keys.both) onScale(k) else keys.end.scaled(lo, hi, k, leastBy(whole)).let { (a, b) -> onRange(a, b) }
    HangKey("÷2", "Halve $what", TIMES_TINT) { by(0.5f) }
    HangKey("×2", "Double $what", TIMES_TINT) { by(2f) }
    SyncKey(keys)
    Box(Modifier.weight(1f).fillMaxHeight().clickable(enabled = usual != null) { usual?.invoke() }.semantics { contentDescription = "Reset the range" }, contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.RestartAlt, null, Modifier.size(15.dp), tint = cardInk(LESS).copy(alpha = if (usual != null) 1f else 0.35f))
    }
}

/** Tapped on: only the picked end, both the same way, both mirrored. */
@Composable
private fun RowScope.SyncKey(keys: RangeKeys) {
    val on = keys.both; val mirror = keys.end == RangeEnd.MIRROR
    Box(
        Modifier.weight(1f).fillMaxHeight().clickable { keys.sync() }.semantics { contentDescription = if (mirror) "Both ends mirrored" else if (on) "Both ends together" else "One end only" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (mirror) Icons.Filled.SettingsEthernet else Icons.Filled.SyncAlt, null,
            Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(if (on) RANGE_TINT else Color.Transparent).padding(3.dp),
            tint = if (on) cardInkOn(RANGE_TINT) else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * What hangs on the two ends of a range and the slider between them, in the fade of [c]: − and + change the
 * end picked in [keys], ÷2 ×2 too ([onScale]: both), then the switch for both and its reset ([usual]; null = nothing to reset). [onWhole]: switches the range's own steps between decimals and
 * whole numbers (null = they are whole anyway). [last]: under the value.
 */
@Composable
internal fun RangeButtons(ends: Dp, c: Color, lo: Float, hi: Float, whole: Boolean, keys: RangeKeys, onRange: (Float, Float) -> Unit, onScale: (Float) -> Unit, usual: (() -> Unit)?, onWhole: (() -> Unit)?, last: @Composable () -> Unit) = Row {
    Row(Modifier.width(ends).height(CARD_ROW).hang(keys.tint(c))) { LessKeys(lo, hi, whole, keys, onRange) }
    Row(Modifier.weight(1f).padding(horizontal = 4.dp).height(CARD_ROW).padding(horizontal = ROUND - 4.dp).hang(keys.tint(c))) { ScaleKeys(lo, hi, whole, keys, onRange, onScale, usual) }
    Row(Modifier.width(ends).height(CARD_ROW).hang(keys.tint(c))) { MoreKeys(lo, hi, whole, keys, onRange) }
    Row(Modifier.width(VALUE_WIDTH / 2 + 4.dp).height(CARD_ROW).hang(c)) {
        if (onWhole != null) HangKey(if (whole) "1" else ".0", if (whole) "Range in whole numbers" else "Range in decimals", c, onClick = onWhole)
    }
    last()
}

/** In a menu, under the slider, which has the whole width: the two ends ([names]) and between them the buttons of the range, as many as there is room for. */
@Composable
internal fun RangeLine(
    names: Pair<String, String>, c: Color, lo: Float, hi: Float, whole: Boolean, keys: RangeKeys, onRange: (Float, Float) -> Unit, onScale: (Float) -> Unit, usual: (() -> Unit)?,
    onDrag: (Float, Boolean) -> Unit, onDone: () -> Unit,
) {
    var room by remember { mutableStateOf(1000) }
    val dp = with(androidx.compose.ui.platform.LocalDensity.current) { room.toDp() }
    Row(Modifier.fillMaxWidth().onSizeChanged { room = it.width }, verticalAlignment = Alignment.CenterVertically) {
        NumberField(names.first, lo, whole, keys.tint(false, c), 52.dp, grip = true, span = hi - lo, left = true, flat = true, bracket = true, picked = keys.has(false), onPick = { keys.high = false }, onDrag = { onDrag(it, false) }, onDone = onDone) { onRange(it, maxOf(hi, it)) }
        Row(Modifier.weight(1f).height(CARD_ROW).padding(horizontal = 9.dp).hang(keys.tint(c))) {
            LessKeys(lo, hi, whole, keys, onRange)
            if (dp > 260.dp) ScaleKeys(lo, hi, whole, keys, onRange, onScale, usual) else SyncKey(keys)
            MoreKeys(lo, hi, whole, keys, onRange)
        }
        NumberField(names.second, hi, whole, keys.tint(true, c), 52.dp, grip = true, span = hi - lo, left = false, flat = true, bracket = true, picked = keys.has(true), onPick = { keys.high = true }, onDrag = { onDrag(it, true) }, onDone = onDone) { onRange(minOf(lo, it), it) }
    }
}

/** The handle of a slider at [at]: a bar, and a dot toward the round ends. */
private fun DrawScope.handle(at: Float, face: Color, edge: Color) {
    val dot = 8.dp.toPx(); val near = ROUND.toPx()
    val x = at.coerceIn(dot * 0.75f, (size.width - dot * 0.75f).coerceAtLeast(dot * 0.75f))
    val k = (minOf(at, size.width - at) / near - 0.35f).coerceIn(0f, 0.65f) / 0.65f
    val w = dot + (3.dp.toPx() - dot) * k; val h = dot + (size.height - dot) * k; val o = 1.dp.toPx()
    drawRoundRect(edge, Offset(x - w / 2 - o, (size.height - h) / 2 - o), Size(w + 2 * o, h + 2 * o), CornerRadius(w / 2 + o))
    drawRoundRect(face, Offset(x - w / 2, (size.height - h) / 2), Size(w, h), CornerRadius(w / 2))
}

/** The value between its range's ends: a drag goes on from where it is. [step]: its marks. [live]: it can be dragged. */
@Composable
internal fun VarSlider(
    value: Float, range: ClosedFloatingPointRange<Float>, tint: Color, step: Float?, free: Boolean, rest: Float, modifier: Modifier,
    onChange: (Float) -> Unit, onCommit: () -> Unit, live: Boolean = true,
) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(ROUND)
    val doubleTap = LocalDoubleTapReset.current
    val reset by rememberUpdatedState { onChange(rest); onCommit() }
    Box(
        modifier.height(CARD_ROW).semantics { contentDescription = "Number slider" }.clip(shape).border(1.dp, lerp(c.outlineVariant, tint, 0.4f), shape)
            .drawBehind {
                val span = range.endInclusive - range.start
                fun x(a: Float) = ((a - range.start) / span).coerceIn(0f, 1f) * size.width
                drawRect(Brush.horizontalGradient(listOf(tint.copy(alpha = 0.06f), tint.copy(alpha = 0.3f))))
                // filled from 0, or from the end next to it
                val z = x(0f); val at = x(value)
                drawRect(tint.copy(alpha = 0.45f), Offset(minOf(z, at), 0f), Size(kotlin.math.abs(at - z), size.height))
                if (step != null && step > 0f && span / step <= 60f) {
                    var k = kotlin.math.ceil(range.start / step - 1e-3f)
                    while (k * step <= range.endInclusive + span * 1e-4f) { drawLine(SNAP_TINT, Offset(x(k * step), size.height * 0.62f), Offset(x(k * step), size.height), 1.dp.toPx()); k++ }
                }
                handle(at, if (live) c.onSurface else c.onSurfaceVariant, c.surface)
            }
            .then(if (!live) Modifier else Modifier.pointerInput(doubleTap) { if (doubleTap) detectTapGestures(onDoubleTap = { reset() }) }
                .slideBy(value, range, onChange, onCommit, free, limited = false)),
    )
}

/** In the slider's place: the wheel that moves the value a tenth as far, and a thin bar with where it is in the range. */
@Composable
internal fun FineSlider(value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, onCommit: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(ROUND); val c = MaterialTheme.colorScheme
    Column(modifier.height(CARD_ROW).clip(shape).border(1.dp, FINE_TINT.copy(alpha = 0.7f), shape).semantics { contentDescription = "Fine wheel" }) {
        FineWheel(value, range.endInclusive - range.start, onChange, onCommit, Modifier.height(CARD_ROW - 6.dp), range = range)
        Box(Modifier.fillMaxWidth().height(6.dp).background(FINE_TINT.copy(alpha = 0.2f)).drawBehind {
            val at = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f) * size.width; val r = size.height / 2
            drawRect(FINE_TINT.copy(alpha = 0.7f), size = Size(at, size.height))
            drawCircle(c.onSurface, r, Offset(at.coerceIn(ROUND.toPx() * 0.6f, size.width - ROUND.toPx() * 0.6f), r))
        })
    }
}

/** A slider with two ends, [lo] and [hi], in [bounds]: a drag moves the one next to the finger ([onEnd]: which it took, true = the high one), a tap picks it for the buttons ([keys]). */
@Composable
internal fun TwoEndSlider(lo: Float, hi: Float, bounds: ClosedFloatingPointRange<Float>, tint: Color, modifier: Modifier, keys: RangeKeys, onEnd: (Boolean) -> Unit, onChange: (Float, Float) -> Unit, onCommit: () -> Unit) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(ROUND)
    val a by rememberUpdatedState(lo); val b by rememberUpdatedState(hi); val room by rememberUpdatedState(bounds)
    val change by rememberUpdatedState(onChange); val done by rememberUpdatedState(onCommit); val took by rememberUpdatedState(onEnd)
    Box(
        modifier.height(CARD_ROW).semantics { contentDescription = "Random slider" }.clip(shape).border(1.dp, tint.copy(alpha = 0.55f), shape)
            .drawBehind {
                fun x(v: Float) = ((v - bounds.start) / (bounds.endInclusive - bounds.start)).coerceIn(0f, 1f) * size.width
                drawRect(tint.copy(alpha = 0.12f)); drawRect(tint.copy(alpha = 0.45f), Offset(x(lo), 0f), Size(x(hi) - x(lo), size.height))
                for (high in listOf(false, true)) handle(x(if (high) hi else lo), if (keys.both) c.onSurface else lerp(keys.tint(high, tint), c.onSurface, if (keys.has(high)) 0f else 0.5f), c.surface)
            }
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    val v = room.start + p.x * (room.endInclusive - room.start) / size.width.coerceAtLeast(1)
                    took(if (a == b) v > a else kotlin.math.abs(v - b) < kotlin.math.abs(v - a))
                }
            }
            .pointerInput(Unit) {
                var high = false; var at = 0f; var per = 0f; var least = 0f; var most = 0f
                detectHorizontalDragGestures(
                    onDragStart = { p ->
                        least = room.start; most = room.endInclusive; per = (most - least) / size.width.coerceAtLeast(1)
                        val v = least + p.x * per
                        high = if (a == b) v > a else kotlin.math.abs(v - b) < kotlin.math.abs(v - a)
                        at = if (high) b else a; took(high)
                    },
                    onDragEnd = { done() }, onDragCancel = { done() },
                ) { ch, dx ->
                    ch.consume(); at += dx * per
                    if (high) change(a, at.coerceIn(a, maxOf(a, most))) else change(at.coerceIn(minOf(b, least), b), b)
                }
            },
    )
}

private const val FREE_SAYS = "Free: a drag changes the value by a share of what it is, small numbers a little, big ones a lot, past the range too."
private const val FINE_SAYS = "Fine: a wheel in the slider's place that moves the value a tenth as far."
private const val RANGE_SAYS = "Range: where the slider ends. Tap Min or Max to pick it: − + ÷2 ×2 change that one (tap again: type it). ⇄: both the same way, once more: mirrored (+ widens, − narrows). Or drag the fields: sideways first, then up and down too."

/** The ? of a number's options: what each does. */
@Composable
internal fun NumberHelp(snap: String, modes: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Box {
        Box(Modifier.size(CARD_ROW).clip(RoundedCornerShape(ROUND)).border(1.dp, c.outlineVariant, RoundedCornerShape(ROUND)).clickable { open = true }.semantics { contentDescription = "What do these do?" }, contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.HelpOutline, null, Modifier.size(16.dp), tint = if (open) c.primary else c.onSurfaceVariant)
        }
        DropdownMenu(open, { open = false }) {
            Column(Modifier.width(300.dp).padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                @Composable
                fun Line(icon: ImageVector?, sign: String, tint: Color, says: String) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.width(26.dp), contentAlignment = Alignment.TopCenter) {
                        if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = cardInk(tint)) else Text(sign, fontSize = 10.sp, lineHeight = 15.sp, fontFamily = FontFamily.Monospace, color = cardInk(tint), maxLines = 1, softWrap = false)
                    }
                    Text(says, Modifier.weight(1f), fontSize = 11.sp, lineHeight = 15.sp, color = c.onSurface)
                }
                if (modes) {
                    Line(Icons.Filled.Casino, "", RANDOM_TINT, "Random: values between the lowest and the highest over the loop, in the slider's place. Tap an end: the buttons change that one. The die picks new ones.")
                    Line(AppIcons.TwoCurves, "", RANDOM_TINT, "Low and High: where the lowest and the highest value are over the loop. Distribution: which values between them come more often.")
                    Line(AppIcons.Wave, "", CURVE_TINT, "Curve: over the loop. × multiplies the value (or the random ones), → Input takes its place (random ones lie around it).")
                    Line(AppIcons.MenuBox, "", MENU_TINT, "In the menus: the box shows all of a part under the value's slider there, the icons beside it single pieces. Yellow = shown.")
                }
                Line(Icons.AutoMirrored.Filled.TrendingUp, "", FREE_TINT, FREE_SAYS)
                Line(Icons.Filled.Adjust, "", FINE_TINT, FINE_SAYS)
                Line(Icons.Filled.SettingsEthernet, "", RANGE_TINT, RANGE_SAYS)
                Line(null, ".0 1", RANGE_TINT, "In the fade: the range's ends go in decimals (steps of 0.1 and 0.5) or whole numbers (1 and 5).")
                Line(null, ".0 1", TIMES_TINT, "On the value: it takes decimals or only whole numbers, also from a curve, random values or a link.")
                Line(null, "÷×", RANGE_TINT, "Half or twice the range.")
                Line(Icons.Filled.RestartAlt, "", DANGER, "The usual range again.")
                Line(AppIcons.Magnet, "", SNAP_TINT, snap)
            }
        }
    }
}

/**
 * A small number: a tap types it. [grip]: dragging it sideways moves it ([onDrag], then [onDone]),
 * by [span] over about 200 dp; [left]: its grip is on that side.
 * [flat]: something hangs under it; [bracket]: a bracket on its inner side opens toward the slider, which reaches half into it.
 * [picked]: the range's buttons change it; if not, a tap picks it first ([onPick]), the next one types. null = there are none.
 */
@Composable
internal fun NumberField(
    label: String, value: Float, int: Boolean, tint: Color?, width: Dp = 40.dp, grip: Boolean = false, span: Float = 1f, left: Boolean = false, flat: Boolean = false, bracket: Boolean = false,
    picked: Boolean? = null, onPick: () -> Unit = {}, onDrag: (Float) -> Unit = {}, onDone: () -> Unit = {}, onValue: (Float) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    var typing by remember { mutableStateOf(false) }
    val cur by rememberUpdatedState(value); val spanNow by rememberUpdatedState(span)
    val move by rememberUpdatedState(onDrag); val done by rememberUpdatedState(onDone); val pick by rememberUpdatedState(onPick)
    val round = if (flat) 0.dp else ROUND; val inner = if (bracket) 0.dp else ROUND
    val shape = if (!bracket) RoundedCornerShape(ROUND) else if (left) RoundedCornerShape(ROUND, inner, inner, round) else RoundedCornerShape(inner, ROUND, round, inner)
    val mark = tint ?: c.outline
    Box(
        Modifier.zIndex(1f).width(width).height(CARD_ROW).drawBehind {
            if (!bracket) return@drawBehind
            // 8 dp out of the field: past the gap (4 dp) and as far into the slider
            val arm = 8.dp.toPx(); val w = 2.dp.toPx(); val x = if (left) size.width else -arm
            for (y in floatArrayOf(0f, size.height - w)) drawRect(mark, Offset(x, y), Size(arm, w))
        }.semantics { contentDescription = "$label field" }
            .clip(shape).background(fieldPlate()).background(if (picked == true) mark.copy(alpha = 0.32f) else Color.Transparent).border(1.dp, if (picked == true) mark else if (bracket) c.outlineVariant else tint ?: c.outlineVariant, shape)
            .drawBehind {
                if (bracket) drawRect(mark, Offset(if (left) size.width - 2.dp.toPx() else 0f, 0f), Size(2.dp.toPx(), size.height))
                if (!grip) return@drawBehind
                val x = if (left) 3.dp.toPx() else size.width - 9.dp.toPx()
                for (i in 0..2) drawRect(mark, Offset(x + i * 2.5.dp.toPx(), size.height * 0.28f), Size(1.dp.toPx(), size.height * 0.44f))
            }
            .then(if (!grip) Modifier else Modifier.pointerInput(Unit) {
                // it begins sideways (up and down scrolls the panel); from then on up and down counts as well
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val start = awaitHorizontalTouchSlopOrCancellation(down.id) { ch, _ -> ch.consume() } ?: return@awaitEachGesture
                    pick(); var v = cur; val per = spanNow / 200.dp.toPx()
                    drag(start.id) { ch ->
                        val d = ch.positionChange(); ch.consume(); v += (d.x - d.y) * per
                        // a tidy number: about a hundredth of the range fine
                        val q = Math.pow(10.0, Math.floor(Math.log10((per * 200.dp.toPx()).toDouble().coerceAtLeast(1e-6)) + 1e-4) - 2)
                        move(java.math.BigDecimal(Math.round(v / q)).multiply(java.math.BigDecimal(q).round(java.math.MathContext(3))).toFloat())
                    }
                    done()
                }
            })
            .clickable { if (picked == false) onPick() else typing = true }.padding(start = if (grip && left) 10.dp else 2.dp, end = if (grip && !left) 10.dp else 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(numberText(value, int), fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false, textAlign = TextAlign.Center, color = if (tint != null) cardInk(tint) else c.onSurface)
    }
    if (typing) NumberEntryDialog(label, value) { x -> typing = false; if (x != null) onValue(if (int) Math.round(x).toFloat() else x) }
}

