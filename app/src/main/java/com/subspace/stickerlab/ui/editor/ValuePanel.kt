package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Input
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ClipEntry
import com.subspace.stickerlab.data.CurveShape
import com.subspace.stickerlab.data.DriveMode
import com.subspace.stickerlab.data.Drivers
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.TrackHint
import com.subspace.stickerlab.data.ValueDriver
import com.subspace.stickerlab.data.ValueMode
import com.subspace.stickerlab.data.VarType
import com.subspace.stickerlab.data.Variables
import com.subspace.stickerlab.data.wholeAt
import com.subspace.stickerlab.ui.common.AppIcons
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.Folds
import com.subspace.stickerlab.ui.common.LabTracks
import com.subspace.stickerlab.ui.common.Tracks

/*
 * The parts of a value's panel ([VarPropertyPanel]): the link's state in its header, its actions, and for a number
 * the three modes ([ValueMode]) that set it, each with its own rows.
 */

internal val RANDOM_TINT = Color(0xFFD9608F)
internal val CURVE_TINT = Color(0xFF9466E8)
private val LINK_TINT = Color(0xFF2FA79A)

private fun tintOf(m: ValueMode) = when (m) { ValueMode.VALUE -> TIMES_TINT; ValueMode.RANDOM -> RANDOM_TINT; ValueMode.CURVE -> CURVE_TINT }

/** Remembered: the link's settings show, right under the header. */
internal const val LINKS_OPEN = "pp/links"

/** Var panel Top Bar: whether the value at [path] is linked, and to what; a tap shows the link's settings. */
@Composable
internal fun LinkStatus(doc: AnimDoc, path: String) {
    Folds.Init()
    val l = Links.into(doc, path)
    val c = MaterialTheme.colorScheme
    val ink = if (l != null) cardInk(LINK_TINT) else c.onSurfaceVariant.copy(alpha = 0.8f)
    val name = if (l == null) "Not linked" else Props.label(doc, l.source).substringAfterLast(" › ")
    Row(
        Modifier.height(32.dp).clip(RoundedCornerShape(8.dp)).clickable { Folds.toggle(LINKS_OPEN, false) }
            .semantics { contentDescription = "Link status" }.padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(if (l == null) Icons.Filled.LinkOff else Icons.Filled.Link, null, Modifier.size(14.dp), tint = ink)
        Text(name, Modifier.widthIn(max = 110.dp), fontSize = 11.sp, fontWeight = if (l != null) FontWeight.SemiBold else FontWeight.Normal, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** What can be done with the value at [path], in groups over a bracket each: pin it | copy, paste, link | reset. [entries]: its clipboard slot. */
@Composable
internal fun ValueActions(path: String, doc: AnimDoc, vm: EditorViewModel, entries: List<ClipEntry>) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val last = entries.firstOrNull()
    Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        val pinned = doc.globals.any { it.path == path }
        // a value of a Node effect's node: also one of the effect's own settings (the Effects tab, under Edit nodes)
        val node = nodeExposable(doc, path)
        if (Props.type(path) in Props.INPUT_TYPES || node != null) ActionGroup(quiet, if (node == null) 1f else 2f) {
            if (Props.type(path) in Props.INPUT_TYPES) ActionIcon(Icons.Filled.PushPin, if (pinned) "Pin: listed in Library › Globals (on)" else "Pin: list it in Library › Globals", if (pinned) MaterialTheme.colorScheme.primary else quiet, lit = pinned) {
                vm.toggleGlobal(path)
                if (!pinned) Folds.set("pp/input", true)
            }
            node?.let { (elId, modId, key) ->
                val on = doc.element(elId)?.mod(modId)?.graph?.exposed?.contains(key) == true
                ActionIcon(Icons.AutoMirrored.Filled.Input, if (on) "Input: a setting of the effect, also in the Effects tab (on)" else "Input: make it a setting of the effect, also in the Effects tab", if (on) MaterialTheme.colorScheme.primary else quiet, lit = on) { vm.toggleNodeExposed(elId, modId, key) }
            }
        }
        if (slotFor(path) != null) ActionGroup(ACT_COPY, 3f) {
            ActionIcon(Icons.Filled.ContentCopy, "Copy", cardInk(ACT_COPY)) { vm.copy(path) }
            ActionIcon(Icons.Filled.ContentPaste, "Paste the last copied", cardInk(ACT_COPY), enabled = last != null) { last?.let { vm.paste(it, path) } }
            val linkable = last != null && last.sourcePath.isNotEmpty() && last.sourcePath != path && Props.exists(doc, last.sourcePath) && Links.compatible(last.sourcePath, path)
            ActionIcon(Icons.Filled.Link, "Link to the last copied", cardInk(LINK_TINT), enabled = linkable) { last?.let { vm.linkFrom(it, path) } }
        }
        if (Props.type(path) == Props.Type.NUMBER) {
            val spec = Props.spec(doc, path)
            val changed = spec != null && Props.number(doc, path) != spec.default || Drivers.mode(doc, path) != ValueMode.VALUE
            ActionGroup(DANGER, 1f) { ActionIcon(Icons.Filled.RestartAlt, "Reset: its default, no curve, no random", cardInk(DANGER), enabled = changed) { vm.resetValue(path) } }
        }
    }
}

/** Icons over a flat bracket in color [c] that holds them together. */
@Composable
private fun RowScope.ActionGroup(c: Color, weight: Float, content: @Composable RowScope.() -> Unit) = Row(
    Modifier.weight(weight).height(40.dp).drawBehind {
        val w = 2.dp.toPx(); val arm = 7.dp.toPx(); val line = c.copy(alpha = 0.75f)
        drawRect(line, Offset(0f, size.height - w), Size(size.width, w))
        for (x in floatArrayOf(0f, size.width - w)) drawRect(line, Offset(x, size.height - arm), Size(w, arm))
    }.padding(bottom = 4.dp),
    content = content,
)

/** An icon without a box; [lit]: a wash behind it (it is on). */
@Composable
private fun RowScope.ActionIcon(icon: ImageVector, says: String, tint: Color, enabled: Boolean = true, lit: Boolean = false, onClick: () -> Unit) = Box(
    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(if (lit) tint.copy(alpha = 0.16f) else Color.Transparent)
        .clickable(enabled = enabled, onClick = onClick).semantics { contentDescription = says },
    contentAlignment = Alignment.Center,
) { Icon(icon, null, Modifier.size(20.dp), tint = tint.copy(alpha = if (enabled) 1f else 0.3f)) }

/** The number at [path] (a decimal or a whole one, [spec]): which of the modes sets it, and that one's rows. */
@Composable
internal fun ValueModes(path: String, now: Float, spec: ParamSpec, doc: AnimDoc, vm: EditorViewModel) {
    val modes = Drivers.drivable(doc, path)
    val mode = if (modes) Drivers.mode(doc, path) else ValueMode.VALUE
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (modes) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val line = MaterialTheme.colorScheme.outlineVariant; val c = MaterialTheme.colorScheme
            for (m in ValueMode.entries) {
                val on = m == mode; val tint = tintOf(m); val ink = if (on) cardInk(tint) else c.onSurface
                Row(
                    Modifier.weight(1f).height(32.dp).drawBehind {
                        val h = (if (on) 3.dp else 1.dp).toPx(); val more = 4.dp.toPx()
                        drawRect(if (on) tint else line, Offset(0f, size.height - h), Size(size.width + if (on) 0f else more, h))
                    }.clickable { if (!on) vm.setValueMode(path, m) }.semantics { contentDescription = "Mode " + m.label + if (on) " on" else "" },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                ) {
                    Icon(when (m) { ValueMode.VALUE -> Icons.Filled.Tune; ValueMode.RANDOM -> Icons.Filled.Casino; ValueMode.CURVE -> AppIcons.Wave }, null, Modifier.size(14.dp), tint = ink)
                    Text(m.label, fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = ink, maxLines = 1)
                }
            }
            NumberHelp("Snap: the slider goes in multiples of the step.", modes = true)
        }
        when (mode) {
            ValueMode.VALUE -> {
                val f = spec.format ?: if (spec.kind == ParamKind.INT) "%.0f" else "%.2f"
                ValueNumber(
                    "pp/number", path, spec, doc.ranges.lastOrNull { it.path == path }?.let { it.min to it.max }, doc, vm, help = !modes, below = true,
                    note = "Usual: " + f.format(spec.min) + " … " + f.format(spec.max) + " · default " + f.format(spec.default) + if (now < spec.min || now > spec.max) " · past the usual range" else "",
                ) { r, live -> vm.setFieldRange(path, r?.first, r?.second, live) }
            }
            ValueMode.RANDOM -> RandomRows(path, spec, doc, vm)
            ValueMode.CURVE -> CurveRows(path, spec, doc, vm)
        }
    }
}

/** Where the loop is now (0..1). */
@Composable
private fun loopTime(doc: AnimDoc, vm: EditorViewModel): Float {
    val index by vm.index.collectAsState()
    return index / doc.output.frames.coerceAtLeast(1).toFloat()
}

/** Random: between which two values, how it gets from one to the next, the course of it. Of a particle setting: every particle its own. */
@Composable
private fun RandomRows(path: String, spec: ParamSpec, doc: AnimDoc, vm: EditorViewModel) {
    val particle = Drivers.perParticle(doc, path)
    val dr = Drivers.of(doc, path)
    val rz = particle?.let { (el, key) -> com.subspace.stickerlab.data.ParticleSpecs.randomField(el, key) }
    if (rz == null && dr == null) return
    val (a, b) = if (rz != null) rz.range(particle.first) else dr!!.lo to dr.hi
    val lo = minOf(a, b); val hi = maxOf(a, b)
    val int = spec.kind == ParamKind.INT || path in doc.wholes
    val wholeKey = "range/$path/whole"
    val whole = int || Folds.isOpen(wholeKey, false)
    fun set(live: Boolean, f: (ValueDriver) -> ValueDriver) = vm.updateDriver(path, live, f)
    fun ends(x: Float, y: Float, live: Boolean = true) {
        fun r(v: Float) = if (whole) Math.round(v).toFloat() else v
        val p = r(minOf(x, y)); val q = r(maxOf(x, y))
        if (rz != null) {
            val f: (AnimDoc) -> AnimDoc = { d -> d.updateElement(particle.first.id) { it.copy(particles = it.particles + (rz.loKey to p.coerceIn(rz.min, rz.max)) + (rz.hiKey to q.coerceIn(rz.min, rz.max))) } }
            if (live) vm.update(f) else vm.edit(f)
        } else set(live) { it.copy(lo = p, hi = q) }
    }
    val fine = Folds.isOpen("pp/random/fine", false)
    val curve = Folds.isOpen("pp/random/curve", true)
    /** The end the wheel moves: the one touched last. */
    var high by remember(path) { mutableStateOf(true) }
    val t = loopTime(doc, vm)
    Column {
        SwitchRow(fine, { Folds.set("pp/random/fine", !fine) }, if (rz == null) curve else null, RANDOM_TINT, { Folds.set("pp/random/curve", !curve) }) {
            if (rz != null) Text("Every particle gets a value of its own.", Modifier.weight(1f).padding(start = 4.dp), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else if (dr != null) {
                Joined(Modifier.weight(1f)) {
                    for (s in listOf(CurveShape.SMOOTH, CurveShape.LINEAR, CurveShape.STEPS)) {
                        val label = if (s == CurveShape.STEPS) "Jumps" else s.label
                        Cell(label, null, RANDOM_TINT, dr.shape == s, says = label, quiet = true) { set(false) { it.copy(shape = s) } }
                    }
                }
                Joined(Modifier.width(34.dp)) {
                    Box(Modifier.weight(1f).fillMaxHeight().background(RANDOM_TINT.copy(alpha = 0.13f)).clickable { set(false) { it.copy(seed = (it.seed + 1) % 1000) } }.semantics { contentDescription = "New random values" }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Casino, null, Modifier.size(16.dp), tint = cardInk(RANDOM_TINT))
                    }
                }
            }
        }
        // the whole range of the setting; a value past it: room for it
        val bounds = minOf(spec.min, lo)..maxOf(spec.max, hi)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            NumberField("Lowest", lo, whole, RANDOM_TINT, 58.dp, grip = true, span = bounds.endInclusive - bounds.start, left = true, flat = true, bracket = true, onDrag = { high = false; ends(minOf(it, hi), hi) }, onDone = vm::commit) { ends(it, maxOf(hi, it), false) }
            if (fine) FineSlider(if (high) hi else lo, bounds, { v -> if (high) ends(lo, maxOf(lo, v)) else ends(minOf(hi, v), hi) }, vm::commit, Modifier.weight(1f))
            else TwoEndSlider(lo, hi, bounds, RANDOM_TINT, Modifier.weight(1f), { high = it }, { x, y -> ends(x, y) }, vm::commit)
            NumberField("Highest", hi, whole, RANDOM_TINT, 58.dp, grip = true, span = bounds.endInclusive - bounds.start, left = false, flat = true, bracket = true, onDrag = { high = true; ends(lo, maxOf(it, lo)) }, onDone = vm::commit) { ends(minOf(lo, it), it, false) }
            ValueBox(if (dr != null && rz == null) doc.wholeAt(path, dr.random(t)) else (lo + hi) / 2f, int, RANDOM_TINT, true, null)
        }
        RangeButtons(
            58.dp, RANDOM_TINT, lo, hi, whole, { x, y -> ends(x, y, false) }, { k -> val m = (lo + hi) / 2f; ends(m - (m - lo) * k, m + (hi - m) * k, false) },
            // (around the value of the slider again)
            { Drivers.randomAround(doc, path).let { ends(it.lo, it.hi, false) } }, if (int) null else ({ Folds.set(wholeKey, !whole) }),
        ) { WholeTab(int, if (spec.kind == ParamKind.INT || rz != null) null else ({ vm.setWhole(path, path !in doc.wholes) })) }
    }
    if (rz != null || dr == null || !curve) return
    if (spec.track == TrackHint.ANGLE) AngleDial("Range", Modifier.size(104.dp), Props.number(doc, path), from = lo, to = hi, onDone = vm::commit, onRange = { x, y -> set(true) { it.copy(lo = x, hi = y) } })
    RandomGraph(dr, t)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.weight(1f)) { CompactSlider("New values", dr.values.toFloat(), 2f..32f, 8f, { v -> set(true) { it.copy(values = Math.round(v)) } }, vm::commit, "%.0f / loop", track = LabTracks.Speed, whole = true) }
        Box(Modifier.weight(1f)) { CompactSlider("Offset", dr.offset, 0f..1f, 0f, { v -> set(true) { it.copy(offset = v) } }, vm::commit, "%.2f", track = Tracks.Plain) }
    }
}

/** The random values over the loop, and where it is now ([t]). */
@Composable
private fun RandomGraph(dr: ValueDriver, t: Float) {
    val grid = MaterialTheme.colorScheme.outlineVariant; val now = MaterialTheme.colorScheme.onSurface; val shape = RoundedCornerShape(9.dp)
    Canvas(Modifier.fillMaxWidth().height(84.dp).clip(shape).background(MaterialTheme.colorScheme.surface).border(1.dp, grid, shape).semantics { contentDescription = "Random values over the loop" }) {
        val span = (dr.hi - dr.lo).let { if (kotlin.math.abs(it) < 1e-6f) 1f else it }; val edge = 7.dp.toPx(); val tall = size.height - 2 * edge
        for (g in 0..2) drawLine(grid, Offset(0f, edge + tall * g / 2f), Offset(size.width, edge + tall * g / 2f), 1f)
        for (g in 1..3) drawLine(grid, Offset(size.width * g / 4f, 0f), Offset(size.width * g / 4f, size.height), 1f)
        val p = Path()
        for (i in 0..200) { val u = i / 200f; val y = edge + tall * (1f - (dr.random(u.coerceAtMost(0.9999f)) - dr.lo) / span); if (i == 0) p.moveTo(0f, y) else p.lineTo(u * size.width, y) }
        drawPath(p, RANDOM_TINT, style = Stroke(2.dp.toPx()))
        drawLine(now, Offset(t * size.width, 0f), Offset(t * size.width, size.height), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
    }
}

/**
 * Curve: it multiplies the slider's value or takes its place ([DriveMode]); the slider and the value stay on top. The curve is its own or a
 * global one, shared by every value curve that uses it.
 */
@Composable
private fun CurveRows(path: String, spec: ParamSpec, doc: AnimDoc, vm: EditorViewModel) {
    val dr0 = Drivers.of(doc, path) ?: return
    val global = Variables.of(doc, dr0.variable)?.takeIf { it.type == VarType.CURVE }
    val dr = dr0.resolved(doc)
    val t = loopTime(doc, vm)
    fun set(live: Boolean, f: (ValueDriver) -> ValueDriver) = vm.updateDriver(path, live, f)
    val times = dr.mode == DriveMode.MULTIPLY
    val fine = Folds.isOpen("pp/curve/fine", false)
    val open = Folds.isOpen("pp/curve", true)
    val int = spec.kind == ParamKind.INT || path in doc.wholes
    val own = doc.ranges.lastOrNull { it.path == path }
    val lo = own?.let { minOf(it.min, it.max) } ?: spec.min; val hi = (own?.let { maxOf(it.min, it.max) } ?: spec.max).let { if (it <= lo) lo + 1f else it }
    val base = Props.number(doc, path) ?: spec.default
    val shown = doc.wholeAt(path, if (times) base * dr.curve(t) * dr.gain else spec.min + dr.curve(t) * (spec.max - spec.min))
    fun fit(x: Float) = if (int) Math.round(x).toFloat() else x
    Column {
        SwitchRow(fine, { Folds.set("pp/curve/fine", !fine) }, open, CURVE_TINT, { Folds.set("pp/curve", !open) }) {
            Joined(Modifier.weight(1.7f)) {
                Cell("× Multiply", null, CURVE_TINT, times, says = "Multiply", quiet = true) { set(false) { it.copy(mode = DriveMode.MULTIPLY) } }
                Cell("→ Input", null, CURVE_TINT, !times, says = "Input", quiet = true) { set(false) { it.copy(mode = DriveMode.INPUT) } }
            }
            if (times) Box(Modifier.weight(1.2f)) { CompactSlider("Gain", dr.gain, 0f..4f, 1f, { v -> set(true) { it.copy(gain = v) } }, vm::commit, "×%.2f", track = LabTracks.Speed) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            fun range(a: Float, b: Float) = vm.setFieldRange(path, a, b)
            NumberField("Min", lo, int, null, 40.dp, left = true, bracket = true) { range(it, maxOf(hi, it)) }
            val change: (Float) -> Unit = { x -> vm.update { Props.setNumber(it, path, fit(x)) } }
            if (times && fine) FineSlider(base, lo..hi, change, vm::commit, Modifier.weight(1f))
            else VarSlider(if (times) base else shown, lo..hi, if (times) TIMES_TINT else MaterialTheme.colorScheme.outline, null, false, spec.default, Modifier.weight(1f), change, vm::commit, live = times)
            NumberField("Max", hi, int, null, 40.dp, left = false, bracket = true) { range(minOf(lo, it), it) }
            ValueBox(if (times) base else shown, int, if (times) TIMES_TINT else CURVE_TINT, true, if (times) ({ x: Float -> vm.setNumber(path, x) }) else null)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (times) "Now " + numberText(shown, int) + ": the value × the curve" else "The curve is the value; the slider's own waits.",
                Modifier.weight(1f).padding(start = 4.dp), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            WholeTab(int, if (spec.kind == ParamKind.INT) null else ({ vm.setWhole(path, path !in doc.wholes) }))
        }
    }
    if (open) CurveBody(path, dr, global, spec, base, t, doc, vm)
}

/** Whose curve it is, the curve, and its settings. */
@Composable
private fun CurveBody(path: String, dr: ValueDriver, global: com.subspace.stickerlab.data.GlobalVariable?, spec: ParamSpec, base: Float, t: Float, doc: AnimDoc, vm: EditorViewModel) {
    // the curve itself (points, shape, repeats): the driver's own or the global's
    fun set(live: Boolean, f: (ValueDriver) -> ValueDriver) = vm.updateDriver(path, live, f)
    fun setCurve(live: Boolean, f: (ValueDriver) -> ValueDriver) =
        if (global != null) vm.updateVariable(global.id, live) { v -> val n = f(dr); v.copy(points = n.points, shape = n.shape, repeats = n.repeats, loop = n.loop) } else set(live, f)
    var naming by remember(path) { mutableStateOf(false) }
    val curves = doc.variables.filter { it.type == VarType.CURVE }
    // (many globals: the bar goes on sideways)
    val wide = curves.size > 2
    Row(if (wide) Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth()) {
        Joined(if (wide) Modifier.width(100.dp * (curves.size + 2)) else Modifier.weight(1f)) {
            Cell("Own curve", null, CURVE_TINT, global == null, says = "Own curve", quiet = true) { vm.setDriverVariable(path, null) }
            for (v in curves) Cell("🌐 " + v.name, null, CURVE_TINT, global?.id == v.id, says = "Global curve " + v.name, quiet = true) { vm.setDriverVariable(path, v.id) }
            Cell("+ New global", null, CURVE_TINT, naming, says = "New global", quiet = true) { naming = !naming }
        }
    }
    if (naming) NameAndCreate(Variables.freeName(doc, VarType.CURVE), "Make global") { name -> vm.driverToVariable(path, name); naming = false }
    if (global != null) Hint("\"${global.name}\" is shared: a change here changes every value curve that uses it.")
    val times = dr.mode == DriveMode.MULTIPLY
    val f = spec.format ?: "%.2f"
    ValueCurveGraph(
        dr.points, dr.shape, dr.repeats, t - dr.offset, if (times) "×%.2f".format(dr.gain) else f.format(spec.max), if (times) "×0" else f.format(spec.min),
        keys = doc.markers,
        keyX = { k -> ((k - dr.offset) * dr.repeats.coerceAtLeast(1)).let { it - kotlin.math.floor(it) } },
        // what the value is where the curve is at height c (0..1)
        valueText = { c -> f.format(if (times) base * c * dr.gain else spec.min + c * (spec.max - spec.min)) },
        onAddMarker = { vm.addMarker() }, onMarker = { id, on -> vm.updateMarker(id) { it.copy(on = on) } },
        onShape = { s -> setCurve(false) { it.copy(shape = s) } }, loop = dr.loop, onLoop = { l -> setCurve(false) { it.copy(loop = l) } },
    ) { pts, live -> setCurve(live) { it.copy(points = pts) } }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box {
            var menu by remember { mutableStateOf(false) }
            Joined(Modifier.width(86.dp)) { Cell("Presets", Icons.Filled.KeyboardArrowDown, CURVE_TINT, false, says = "Curve presets", quiet = true) { menu = true } }
            DropdownMenu(menu, { menu = false }) {
                for ((name, pts) in ValueDriver.PRESETS) DropdownMenuItem({ Text((if (dr.points == pts) "✓ " else "") + name, fontSize = 13.sp) }, { menu = false; setCurve(false) { it.copy(points = pts) } })
            }
        }
        Box(Modifier.weight(1f)) { CompactSlider("Repeats", dr.repeats.toFloat(), 1f..8f, 1f, { v -> setCurve(true) { it.copy(repeats = Math.round(v)) } }, vm::commit, "%.0f×", track = Tracks.Plain, whole = true) }
        Box(Modifier.weight(1f)) { CompactSlider("Offset", dr.offset, 0f..1f, 0f, { v -> set(true) { it.copy(offset = v) } }, vm::commit, "%.2f", track = Tracks.Plain) }
    }
}
