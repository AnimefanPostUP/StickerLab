package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.Touch
import com.subspace.stickerlab.ui.common.dragOn
import com.subspace.stickerlab.ui.common.restFirst
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SettingsEthernet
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.MenuParts
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.VarType
import com.subspace.stickerlab.data.Variables
import com.subspace.stickerlab.data.wholeAt
import com.subspace.stickerlab.ui.common.AppIcons
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.Folds
import com.subspace.stickerlab.ui.common.LabTracks
import com.subspace.stickerlab.ui.common.MenuExtras
import com.subspace.stickerlab.ui.common.Tracks

/*
 * The parts of a value's panel ([VarPropertyPanel]): the link's state in its header, its actions, and for a number
 * three boxes: the value, its random values, its curve. Of each box, any part can also show in the menus ([MenuParts]).
 */

internal val RANDOM_TINT = Color(0xFFD9608F)
internal val CURVE_TINT = Color(0xFF9466E8)
private val LINK_TINT = Color(0xFF2FA79A)

/** What also shows in the menus: yellow. */
internal val MENU_TINT = Color(0xFFFFC857)
private val LOW_TINT = Color(0xFF4F86EE)
private val HIGH_TINT = Color(0xFFE5534B)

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
            val changed = spec != null && Props.number(doc, path) != spec.default || Drivers.randomOn(doc, path) || Drivers.curveOn(doc, path)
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

/** The number at [path] (a decimal or a whole one, [spec]) in boxes: what its slider says, random values, a curve. */
@Composable
internal fun ValueBoxes(path: String, now: Float, spec: ParamSpec, doc: AnimDoc, vm: EditorViewModel) {
    val moves = Drivers.drivable(doc, path)
    val random = moves && Drivers.randomOn(doc, path); val curve = moves && Drivers.curveOn(doc, path)
    val input = curve && Drivers.curve(doc, path)?.mode == DriveMode.INPUT
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PartBox("Value", AppIcons.SliderLine, TIMES_TINT, "pp/value", path, MenuParts.VALUE, doc, vm, help = moves) {
            val f = spec.format ?: if (spec.kind == ParamKind.INT) "%.0f" else "%.2f"
            ValueNumber(
                "pp/number", path, spec, doc.ranges.lastOrNull { it.path == path }?.let { it.min to it.max }, doc, vm, help = !moves, below = true,
                note = when {
                    input -> "The curve takes its place (Curve › Input)."
                    random -> "Random values take its place."
                    else -> "Usual: " + f.format(spec.min) + " … " + f.format(spec.max) + " · default " + f.format(spec.default) + if (now < spec.min || now > spec.max) " · past the usual range" else ""
                },
            ) { r, live -> vm.setFieldRange(path, r?.first, r?.second, live) }
        }
        if (!moves) return@Column
        PartBox("Random", Icons.Filled.Casino, RANDOM_TINT, "pp/random", path, randomParts(doc, path), doc, vm, random, { vm.switchDriver(path, random = true, on = it) }) { RandomBox(path, spec, doc, vm) }
        PartBox("Curve", AppIcons.Wave, CURVE_TINT, "pp/curve", path, MenuParts.CURVE, doc, vm, curve, { vm.switchDriver(path, random = false, on = it) }) {
            Drivers.curve(doc, path)?.let { CurveMode(path, it, random, spec, doc, vm); CurveLine(path, it, spec, doc, vm); CurveTimes(path, it, doc, vm) }
        }
    }
}

/** The parts the random values of [path] have: those of particles differ by particle, not over the loop. */
private fun randomParts(doc: AnimDoc, path: String) = if (ownRandom(doc, path) != null || Drivers.random(doc, path) == null && Drivers.perParticle(doc, path) != null) listOf(MenuParts.ENDS, MenuParts.SPREAD) else MenuParts.RANDOM

/** The random range every particle takes its own value of [path] from. */
private fun ownRandom(doc: AnimDoc, path: String): Pair<Element, ParticleSpecs.Randomizer>? = Drivers.perParticle(doc, path)?.let { (el, key) -> ParticleSpecs.randomField(el, key)?.let { el to it } }

/**
 * What belongs together, in a box: its name (a tap folds it), which of its [parts] the menus show too, and if it can be off its switch
 * ([onSwitch]): off, only this line is left.
 */
@Composable
private fun PartBox(
    name: String, icon: ImageVector, tint: Color, fold: String, path: String, parts: List<String>, doc: AnimDoc, vm: EditorViewModel, on: Boolean = true, onSwitch: ((Boolean) -> Unit)? = null, help: Boolean = false,
    content: @Composable () -> Unit,
) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(12.dp)
    val open = on && Folds.isOpen(fold, true)
    val ink = if (on) cardInk(tint) else c.onSurfaceVariant
    Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, if (on) tint.copy(alpha = 0.6f) else c.outlineVariant, shape)) {
        Row(Modifier.fillMaxWidth().height(36.dp).background(if (on) tint.copy(alpha = 0.16f) else Color.Transparent), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).fillMaxHeight().clickable { if (on) Folds.set(fold, !open) else { Folds.set(fold, true); onSwitch?.invoke(true) } }.semantics { contentDescription = "$name settings" }.padding(start = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(icon, null, Modifier.size(16.dp), tint = ink)
                Text(name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) c.onSurface else c.onSurfaceVariant, maxLines = 1)
                if (on && !open) Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(16.dp), tint = c.onSurfaceVariant)
            }
            if (help) NumberHelp("Snap: the slider goes in multiples of the step.", modes = true)
            MenuPartsBar(path, parts, doc, vm)
            if (onSwitch != null) MiniSwitch(on, tint, "$name " + if (on) "on" else "off") { if (!on) Folds.set(fold, true); onSwitch(!on) } else Spacer(Modifier.width(6.dp))
        }
        if (open) Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) { content() }
    }
}

@Composable
private fun MiniSwitch(on: Boolean, tint: Color, says: String, onClick: () -> Unit) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.width(50.dp).fillMaxHeight().clickable(onClick = onClick).semantics { contentDescription = says }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(32.dp, 18.dp)) {
            val r = size.height / 2
            drawRoundRect(if (on) tint else quiet.copy(alpha = 0.35f), cornerRadius = CornerRadius(r))
            drawCircle(if (on) Color.White else quiet, r - 3.dp.toPx(), Offset(if (on) size.width - r else r, r))
        }
    }
}

/** What the icon of a part in the [MenuPartsBar] is and says. */
private fun menuPart(part: String): Pair<ImageVector, String> = when (part) {
    MenuParts.SLIDER -> AppIcons.SliderLine to "the slider"
    MenuParts.RANGE -> Icons.Filled.SettingsEthernet to "the range"
    MenuParts.SNAP -> AppIcons.Magnet to "the steps"
    MenuParts.ENDS -> Icons.Filled.SettingsEthernet to "lowest and highest"
    MenuParts.LINES -> AppIcons.TwoCurves to "the low and high curves"
    MenuParts.SPREAD -> AppIcons.Spread to "the distribution"
    MenuParts.PACE -> Icons.Filled.Schedule to "how many values, offset"
    MenuParts.MODE -> Icons.Filled.Close to "multiply or input"
    MenuParts.LINE -> AppIcons.Wave to "the curve"
    else -> Icons.Filled.Schedule to "repeats, offset"
}

/** A box that shows all of [parts] in the menus (or none), and in brackets each of them: yellow = shown there. */
@Composable
private fun MenuPartsBar(path: String, parts: List<String>, doc: AnimDoc, vm: EditorViewModel) {
    val c = MaterialTheme.colorScheme
    val lit = if (c.surface.luminance() > 0.5f) Color(0xFFB07400) else MENU_TINT
    val quiet = c.onSurfaceVariant.copy(alpha = 0.6f)
    val shown = MenuParts.of(doc, path)
    val all = shown.containsAll(parts); val some = parts.any { it in shown }
    Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun key(icon: ImageVector, says: String, tint: Color, size: Int, onClick: () -> Unit) = Box(Modifier.width(27.dp).fillMaxHeight().clickable(onClick = onClick).semantics { contentDescription = says }, contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(size.dp), tint = tint)
        }
        key(AppIcons.MenuBox, IN_MENUS + (if (all) "all of it (shown)" else "all of it"), if (all) lit else if (some) lit.copy(alpha = 0.6f) else quiet, 18) { vm.setMenuParts(path, parts, !all) }
        Row(
            Modifier.fillMaxHeight().drawBehind {
                val w = 1.5.dp.toPx(); val arm = 4.dp.toPx(); val y0 = 7.dp.toPx(); val y1 = size.height - y0
                for (right in listOf(false, true)) {
                    val x = if (right) size.width - w else 0f
                    drawRect(c.outline, Offset(x, y0), Size(w, y1 - y0))
                    for (y in floatArrayOf(y0, y1 - w)) drawRect(c.outline, Offset(if (right) size.width - arm else 0f, y), Size(arm, w))
                }
            }.padding(horizontal = 3.dp),
        ) {
            for (part in parts) { val (icon, says) = menuPart(part); val on = part in shown; key(icon, IN_MENUS + says + if (on) " (shown)" else "", if (on) lit else quiet, 16) { vm.setMenuParts(path, listOf(part), !on) } }
        }
    }
}

private const val IN_MENUS = "In the menus: "

/** What the menus show with the slider of [path] (yellow in its boxes); null = only the slider. */
internal fun menuExtras(doc: AnimDoc, path: String, vm: EditorViewModel): MenuExtras? {
    val parts = doc.menuParts[path] ?: return null
    if (Props.type(path) != Props.Type.NUMBER) return null
    // (a node's value may have no range of its own)
    val spec = (Props.spec(doc, path) ?: Props.number(doc, path)?.let { ownSpec(path, it) })?.takeIf { it.kind == ParamKind.FLOAT || it.kind == ParamKind.INT } ?: return null
    val moves = Drivers.drivable(doc, path)
    val random = if (moves && Drivers.randomOn(doc, path)) randomParts(doc, path).filter { it in parts } else emptyList()
    val curve = if (moves && Drivers.curveOn(doc, path)) MenuParts.CURVE.filter { it in parts } else emptyList()
    val value = listOf(MenuParts.RANGE, MenuParts.SNAP).filter { it in parts }
    val slider = MenuParts.SLIDER in parts
    if (value.isEmpty() && random.isEmpty() && curve.isEmpty()) return if (slider) null else MenuExtras(false, null)
    return MenuExtras(slider) {
        val line = MENU_TINT.copy(alpha = 0.7f)
        Column(
            Modifier.fillMaxWidth().drawBehind { drawRect(line, Offset(2.dp.toPx(), 0f), Size(2.dp.toPx(), size.height)) }.padding(start = 8.dp, bottom = 2.dp).semantics { contentDescription = "More of " + spec.label },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (value.isNotEmpty()) ValueNumber("menu/$path", path, spec, doc.ranges.lastOrNull { it.path == path }?.let { it.min to it.max }, doc, vm, only = value) { r, live -> vm.setFieldRange(path, r?.first, r?.second, live) }
            if (random.isNotEmpty()) {
                if (MenuParts.ENDS in random) RandomEnds(path, spec, doc, vm, menu = true)
                Drivers.random(doc, path)?.takeIf { ownRandom(doc, path) == null }?.let { dr ->
                    if (MenuParts.LINES in random) RandomLines(path, dr, doc, vm, spread = false)
                    if (MenuParts.SPREAD in random) SpreadPicker(dr.dist, { p, live -> vm.updateDriver(path, live, random = true) { it.copy(dist = p) } }, vm::commit)
                    if (MenuParts.PACE in random) RandomPace(path, dr, vm)
                }
                ownRandom(doc, path)?.takeIf { MenuParts.SPREAD in random }?.let { (el, rz) -> OwnSpread(el, rz, vm) }
            }
            Drivers.curve(doc, path)?.takeIf { curve.isNotEmpty() }?.let { dr ->
                if (MenuParts.MODE in curve) CurveMode(path, dr, Drivers.randomOn(doc, path), spec, doc, vm)
                if (MenuParts.LINE in curve) CurveLine(path, dr, spec, doc, vm)
                if (MenuParts.TIMES in curve) CurveTimes(path, dr, doc, vm)
            }
        }
    }
}

/** For a value without a range of its own: room around what it is [now]. */
internal fun ownSpec(path: String, now: Float): ParamSpec { val r = maxOf(1f, 2f * kotlin.math.abs(now)); return ParamSpec(path, "", -r, r, now) }

/** Where the loop is now (0..1). */
@Composable
private fun loopTime(doc: AnimDoc, vm: EditorViewModel): Float {
    val index by vm.index.collectAsState()
    return index / doc.output.frames.coerceAtLeast(1).toFloat()
}

/** Random: between which two values, how it gets from one to the next, the course of it. Of a particle setting: every particle its own. */
@Composable
private fun RandomBox(path: String, spec: ParamSpec, doc: AnimDoc, vm: EditorViewModel) {
    RandomEnds(path, spec, doc, vm)
    ownRandom(doc, path)?.let { (el, rz) -> OwnSpread(el, rz, vm); return }
    val dr = Drivers.random(doc, path) ?: return
    if (!Folds.isOpen(RANDOM_GRAPH, true)) return
    if (spec.track == TrackHint.ANGLE) AngleDial(
        "Range", Modifier.size(104.dp), Props.number(doc, path), from = minOf(dr.lo, dr.hi), to = maxOf(dr.lo, dr.hi), onDone = vm::commit,
        onRange = { x, y -> vm.updateDriver(path, true, random = true) { it.copy(lo = x, hi = y) } },
    )
    RandomLines(path, dr, doc, vm, spread = true)
    RandomPace(path, dr, vm)
}

private const val RANDOM_GRAPH = "pp/random/curve"

/** The lowest and the highest random value; [menu]: only the slider over the whole width and its buttons, for under a value's slider in a menu. */
@Composable
private fun RandomEnds(path: String, spec: ParamSpec, doc: AnimDoc, vm: EditorViewModel, menu: Boolean = false) {
    val own = ownRandom(doc, path)
    val dr = Drivers.random(doc, path)
    if (own == null && dr == null) return
    val (a, b) = if (own != null) own.second.range(own.first) else dr!!.lo to dr.hi
    val lo = minOf(a, b); val hi = maxOf(a, b)
    val int = spec.kind == ParamKind.INT || path in doc.wholes
    val wholeKey = "range/$path/whole"
    val whole = int || Folds.isOpen(wholeKey, false)
    fun set(live: Boolean, f: (ValueDriver) -> ValueDriver) = vm.updateDriver(path, live, random = true, f = f)
    fun ends(x: Float, y: Float, live: Boolean = true) {
        fun r(v: Float) = if (whole) Math.round(v).toFloat() else v
        val p = r(minOf(x, y)); val q = r(maxOf(x, y))
        if (own != null) {
            val (el, rz) = own
            val f: (AnimDoc) -> AnimDoc = { d -> d.updateElement(el.id) { it.copy(particles = it.particles + (rz.loKey to p.coerceIn(rz.min, rz.max)) + (rz.hiKey to q.coerceIn(rz.min, rz.max))) } }
            if (live) vm.update(f) else vm.edit(f)
        } else set(live) { it.copy(lo = p, hi = q) }
    }
    // the whole range of the setting; a value past it: room for it
    val bounds = minOf(spec.min, lo)..maxOf(spec.max, hi)
    val scale: (Float) -> Unit = { k -> val m = (lo + hi) / 2f; ends(m - (m - lo) * k, m + (hi - m) * k, false) }
    // (around the value of the slider again)
    val usual: () -> Unit = { Drivers.randomAround(doc, path).let { ends(it.lo, it.hi, false) } }
    val keys = rangeKeys("random/$path/ends")
    if (menu) {
        TwoEndSlider(lo, hi, bounds, RANDOM_TINT, Modifier.fillMaxWidth(), keys, { keys.high = it }, { x, y -> ends(x, y) }, vm::commit)
        RangeLine("Lowest" to "Highest", RANDOM_TINT, lo, hi, whole, keys, { x, y -> ends(x, y, false) }, scale, usual, { x, high -> if (high) ends(lo, maxOf(x, lo)) else ends(minOf(x, hi), hi) }, vm::commit)
        return
    }
    val fine = Folds.isOpen("pp/random/fine", false)
    val graph = Folds.isOpen(RANDOM_GRAPH, true)
    val t = loopTime(doc, vm)
    Column {
        SwitchRow(fine, { Folds.set("pp/random/fine", !fine) }, if (own == null) graph else null, RANDOM_TINT, { Folds.set(RANDOM_GRAPH, !graph) }) {
            if (own != null) Text("Every particle gets a value of its own.", Modifier.weight(1f).padding(start = 4.dp), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else if (dr != null) Joined(Modifier.weight(1f)) {
                for (s in listOf(CurveShape.SMOOTH, CurveShape.LINEAR, CurveShape.STEPS)) {
                    val label = if (s == CurveShape.STEPS) "Jumps" else s.label
                    Cell(label, null, RANDOM_TINT, dr.shape == s, says = label, quiet = true) { set(false) { it.copy(shape = s) } }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            NumberField("Lowest", lo, whole, keys.tint(false, RANDOM_TINT), 58.dp, grip = true, span = bounds.endInclusive - bounds.start, left = true, flat = true, bracket = true, picked = keys.has(false), onPick = { keys.high = false }, onDrag = { ends(minOf(it, hi), hi) }, onDone = vm::commit) { ends(it, maxOf(hi, it), false) }
            if (fine) FineSlider(if (keys.high) hi else lo, bounds, { v -> if (keys.high) ends(lo, maxOf(lo, v)) else ends(minOf(hi, v), hi) }, vm::commit, Modifier.weight(1f))
            else TwoEndSlider(lo, hi, bounds, RANDOM_TINT, Modifier.weight(1f), keys, { keys.high = it }, { x, y -> ends(x, y) }, vm::commit)
            NumberField("Highest", hi, whole, keys.tint(true, RANDOM_TINT), 58.dp, grip = true, span = bounds.endInclusive - bounds.start, left = false, flat = true, bracket = true, picked = keys.has(true), onPick = { keys.high = true }, onDrag = { ends(lo, maxOf(it, lo)) }, onDone = vm::commit) { ends(minOf(lo, it), it, false) }
            ValueBox(if (dr != null && own == null) doc.wholeAt(path, dr.random(t)) else (lo + hi) / 2f, int, RANDOM_TINT, true, null)
        }
        RangeButtons(58.dp, RANDOM_TINT, lo, hi, whole, keys, { x, y -> ends(x, y, false) }, scale, usual, if (int) null else ({ Folds.set(wholeKey, !whole) })) {
            WholeTab(int, if (spec.kind == ParamKind.INT || own != null) null else ({ vm.setWhole(path, path !in doc.wholes) }))
        }
    }
}

/** How many values the loop has, and where it begins. */
@Composable
private fun RandomPace(path: String, dr: ValueDriver, vm: EditorViewModel) = Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    fun set(f: (ValueDriver) -> ValueDriver) = vm.updateDriver(path, true, random = true, f = f)
    Box(Modifier.weight(1f)) { CompactSlider("New values", dr.values.toFloat(), 2f..32f, 8f, { v -> set { it.copy(values = Math.round(v)) } }, vm::commit, "%.0f / loop", track = LabTracks.Speed, whole = true) }
    Box(Modifier.weight(1f)) { CompactSlider("Offset", dr.offset, 0f..1f, 0f, { v -> set { it.copy(offset = v) } }, vm::commit, "%.2f", track = Tracks.Plain) }
}

/**
 * The lowest and the highest random value over the loop, each a curve to draw, with the values between them; the darker, the more of them come
 * there. [spread]: at the right how they lie now, and how they spread can be picked too ([SpreadPicker]).
 */
@Composable
private fun RandomLines(path: String, dr: ValueDriver, doc: AnimDoc, vm: EditorViewModel, spread: Boolean) {
    var sel by remember(path) { mutableStateOf(1) }
    val t = loopTime(doc, vm)
    fun set(live: Boolean, f: (ValueDriver) -> ValueDriver) = vm.updateDriver(path, live, random = true, f = f)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Joined(Modifier.weight(1f)) {
            Cell("Low", null, LOW_TINT, sel == 0, says = "Low curve", quiet = true) { sel = 0 }
            Cell("High", null, HIGH_TINT, sel == 1, says = "High curve", quiet = true) { sel = 1 }
            if (spread) Cell("Distribution", null, RANDOM_TINT, sel == 2, says = "Distribution", quiet = true, weight = 1.3f) { sel = 2 }
        }
        Joined(Modifier.width(34.dp)) {
            Box(Modifier.weight(1f).fillMaxHeight().background(RANDOM_TINT.copy(alpha = 0.13f)).clickable { set(false) { it.copy(seed = (it.seed + 1) % 1000) } }.semantics { contentDescription = "New random values" }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Casino, null, Modifier.size(16.dp), tint = cardInk(RANDOM_TINT))
            }
        }
    }
    val shares = remember(dr.dist) { spreadOver(dr.dist.takeIf { it.size >= 2 }, 12) }
    Row(Modifier.height(132.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        RandomGraph(dr, t, shares, if (sel < 2) sel == 1 else null, Modifier.weight(1f)) { pts, live -> set(live) { if (sel == 1) it.copy(high = pts) else it.copy(low = pts) } }
        if (spread) SpreadHill(dr, t, shares, Modifier.width(48.dp).clickable { sel = 2 })
    }
    if (sel == 2 && spread) SpreadPicker(dr.dist, { p, live -> set(live) { it.copy(dist = p) } }, vm::commit)
    else Text(
        "Tap the picture to put a joint into the ${if (sel == 1) "high" else "low"} curve, drag it; dragged out of the picture it is gone.",
        Modifier.padding(start = 4.dp), fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val GRAPH_EDGE = 9.dp

@Composable
private fun Modifier.plate(): Modifier { val shape = RoundedCornerShape(9.dp); return clip(shape).background(fieldPlate()).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape) }

/** The band of the random values of [dr] over the loop, and where it is now ([t]); [high]: which of its two curves is drawn on (null = neither). */
@Composable
private fun RandomGraph(dr: ValueDriver, t: Float, shares: FloatArray, high: Boolean?, modifier: Modifier, onPoints: (List<CurvePoint>, Boolean) -> Unit) {
    val grid = MaterialTheme.colorScheme.outlineVariant; val ink = MaterialTheme.colorScheme.onSurface
    /** One that stays at its end: a joint there to take hold of. */
    val points = when (high) { null -> emptyList(); true -> dr.high.ifEmpty { listOf(CurvePoint(0.5f, 1f)) }; false -> dr.low.ifEmpty { listOf(CurvePoint(0.5f, 0f)) } }
    val cur by rememberUpdatedState(points); val change by rememberUpdatedState(onPoints)
    val edge = with(LocalDensity.current) { GRAPH_EDGE.toPx() }; val hit = with(LocalDensity.current) { 26.dp.toPx() }
    Canvas(
        modifier.fillMaxHeight().plate().semantics { contentDescription = "Random values over the loop" }
            .then(if (high == null) Modifier else Modifier.pointerInput(high) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false); val touch = restFirst(down); if (touch == Touch.LEFT) return@awaitEachGesture
                    fun at(o: Offset) = CurvePoint((o.x / size.width).coerceIn(0f, 0.995f), (1f - (o.y - edge) / (size.height - 2 * edge)).coerceIn(0f, 1f))
                    fun far(p: CurvePoint) = (Offset(p.x * size.width, edge + (1f - p.y) * (size.height - 2 * edge)) - down.position).getDistance()
                    // the joint under the finger, or a new one there
                    val before = cur; var work = before; var i = work.indices.minByOrNull { far(work[it]) } ?: -1
                    if (i < 0 || far(work[i]) > hit) { if (work.size >= 12) return@awaitEachGesture; work = work + at(down.position); i = work.lastIndex; change(work.sortedBy { it.x }, true) }
                    var out = false; val added = work !== before
                    val swiped = touch == Touch.DRAG && dragOn(down) { p ->
                        out = p.y < -hit || p.y > size.height + hit
                        work = work.mapIndexed { k, q -> if (k == i) at(p) else q }
                        change(work.filterIndexed { k, _ -> k != i || !out }.sortedBy { it.x }, true)
                    }
                    // (a quick short swipe was meant for the list: as it was)
                    if (swiped && !out) change(before, false) else if (added || touch == Touch.DRAG) change(work.filterIndexed { k, _ -> k != i || !out }.sortedBy { it.x }, false)
                }
            }),
    ) {
        val span = (dr.hi - dr.lo).let { if (kotlin.math.abs(it) < 1e-6f) 1f else it }; val tall = size.height - 2 * edge
        fun y(v: Float) = edge + tall * (1f - (v - dr.lo) / span)
        for (g in 0..2) drawLine(grid, Offset(0f, edge + tall * g / 2f), Offset(size.width, edge + tall * g / 2f), 1f)
        val n = 80
        val low = FloatArray(n + 1) { y(dr.lowAt(it / n.toFloat())) }; val top = FloatArray(n + 1) { y(dr.highAt(it / n.toFloat())) }
        // the band in strips from the low to the high curve
        for (k in shares.indices) {
            val a = k / shares.size.toFloat(); val b = (k + 1f) / shares.size
            val strip = Path()
            for (i in 0..n) { val x = i / n.toFloat() * size.width; val yy = low[i] + (top[i] - low[i]) * b; if (i == 0) strip.moveTo(x, yy) else strip.lineTo(x, yy) }
            for (i in n downTo 0) strip.lineTo(i / n.toFloat() * size.width, low[i] + (top[i] - low[i]) * a)
            strip.close(); drawPath(strip, RANDOM_TINT.copy(alpha = 0.05f + 0.45f * shares[k]))
        }
        fun line(v: (Int) -> Float, steps: Int, c: Color, w: Float) { val p = Path(); for (i in 0..steps) { val x = i / steps.toFloat() * size.width; if (i == 0) p.moveTo(x, v(i)) else p.lineTo(x, v(i)) }; drawPath(p, c, style = Stroke(w)) }
        line({ y(dr.random((it / 200f).coerceAtMost(0.9999f))) }, 200, ink, 1.6.dp.toPx())
        line({ low[it] }, n, LOW_TINT, (if (high == false) 2.6 else 1.4).dp.toPx())
        line({ top[it] }, n, HIGH_TINT, (if (high == true) 2.6 else 1.4).dp.toPx())
        for (p in points) drawJoint(Offset(p.x * size.width, edge + (1f - p.y) * tall))
        drawLine(ink, Offset(t * size.width, 0f), Offset(t * size.width, size.height), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
    }
}

/** Beside the band, on its height: how the values lie between the lowest and the highest at [t]: the wider, the more come there. */
@Composable
private fun SpreadHill(dr: ValueDriver, t: Float, shares: FloatArray, modifier: Modifier) = Canvas(modifier.fillMaxHeight().plate().semantics { contentDescription = "How the values lie now" }) {
    val span = (dr.hi - dr.lo).let { if (kotlin.math.abs(it) < 1e-6f) 1f else it }; val edge = GRAPH_EDGE.toPx(); val tall = size.height - 2 * edge
    fun y(v: Float) = edge + tall * (1f - (v - dr.lo) / span)
    val a = y(dr.lowAt(t)); val b = y(dr.highAt(t))
    val hill = Path().apply {
        moveTo(0f, a)
        for (k in shares.indices) lineTo((shares[k] * 0.85f + 0.03f) * size.width, a + (b - a) * (k + 0.5f) / shares.size)
        lineTo(0f, b); close()
    }
    drawPath(hill, RANDOM_TINT.copy(alpha = 0.4f)); drawPath(hill, RANDOM_TINT, style = Stroke(1.5.dp.toPx()))
    drawLine(LOW_TINT, Offset(0f, a), Offset(size.width, a), 1.4.dp.toPx()); drawLine(HIGH_TINT, Offset(0f, b), Offset(size.width, b), 1.4.dp.toPx())
}

/** Which values of the range come more often: ready ones, and a curve to draw by hand. */
@Composable
private fun SpreadPicker(dist: List<CurvePoint>, onDist: (List<CurvePoint>, Boolean) -> Unit, commit: () -> Unit) {
    val even = ParticleSpecs.DISTRIBUTIONS[0].second
    val now = dist.takeIf { it.size >= 2 } ?: even
    val at = ParticleSpecs.DISTRIBUTIONS.indexOfFirst { it.second == now }
    val drawn = at < 0 || Folds.isOpen("pp/spread/own", false)
    val ink = cardInk(RANDOM_TINT)
    Joined(Modifier.fillMaxWidth(), 44.dp) {
        @Composable
        fun cell(name: String, pts: List<CurvePoint>, on: Boolean, onClick: () -> Unit) = Column(
            Modifier.weight(1f).fillMaxHeight().background(if (on) RANDOM_TINT.copy(alpha = 0.3f) else Color.Transparent).clickable(onClick = onClick).semantics { contentDescription = "Distribution: $name" },
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(Modifier.size(34.dp, 24.dp)) { distribution(pts, ink) }
            Text(name, fontSize = 8.sp, lineHeight = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
        }
        ParticleSpecs.DISTRIBUTIONS.forEachIndexed { i, (name, pts) -> cell(name, pts, !drawn && i == at) { Folds.set("pp/spread/own", false); onDist(if (i == 0) emptyList() else pts, false) } }
        cell("Own", now, drawn) { Folds.set("pp/spread/own", true) }
    }
    if (drawn) DistributionGraph(now, onDist, commit)
}

/** [SpreadPicker] of a random particle setting. */
@Composable
private fun OwnSpread(el: Element, rz: ParticleSpecs.Randomizer, vm: EditorViewModel) = SpreadPicker(el.particleDist[rz.key].orEmpty(), { p, live ->
    val f: (AnimDoc) -> AnimDoc = { d -> d.updateElement(el.id) { it.copy(particleDist = if (p.isEmpty()) it.particleDist - rz.key else it.particleDist + (rz.key to p)) } }
    if (live) vm.update(f) else vm.edit(f)
}, vm::commit)

/** What the curve does with the value ([DriveMode]): it multiplies it (or its random values, [random]) or takes its place. */
@Composable
private fun CurveMode(path: String, dr0: ValueDriver, random: Boolean, spec: ParamSpec, doc: AnimDoc, vm: EditorViewModel) {
    val dr = dr0.resolved(doc); val t = loopTime(doc, vm)
    fun set(live: Boolean, f: (ValueDriver) -> ValueDriver) = vm.updateDriver(path, live, f = f)
    val times = dr.mode == DriveMode.MULTIPLY
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Joined(Modifier.weight(1.4f)) {
            Cell("× Multiply", null, CURVE_TINT, times, says = "Multiply", quiet = true) { set(false) { it.copy(mode = DriveMode.MULTIPLY) } }
            Cell("→ Input", null, CURVE_TINT, !times, says = "Input", quiet = true) { set(false) { it.copy(mode = DriveMode.INPUT) } }
        }
        if (times) Box(Modifier.weight(1.2f)) { CompactSlider("Gain", dr.gain, 0f..4f, 1f, { v -> set(true) { it.copy(gain = v) } }, vm::commit, "×%.2f", track = LabTracks.Speed) }
    }
    val by = dr.curve(t) * dr.gain; val int = spec.kind == ParamKind.INT || path in doc.wholes
    val input = numberText(doc.wholeAt(path, Drivers.ends(doc, path, spec).let { (a, b) -> a + dr.curve(t) * (b - a) }), int)
    Text(
        when {
            times && random -> "Now ×" + "%.2f".format(by) + ": it scales the random values."
            times -> "Now " + numberText(doc.wholeAt(path, (Props.number(doc, path) ?: spec.default) * by), int) + ": the value × the curve."
            random -> "Now $input: the random values lie around it."
            else -> "Now $input: the curve is the value, the slider's own waits."
        },
        Modifier.padding(start = 4.dp), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Changes the curve itself (points, shape, repeats): that of [dr0], or the global one it uses. */
private fun setCurve(path: String, dr0: ValueDriver, doc: AnimDoc, vm: EditorViewModel, live: Boolean, f: (ValueDriver) -> ValueDriver) {
    val global = Variables.of(doc, dr0.variable)?.takeIf { it.type == VarType.CURVE }
    if (global != null) vm.updateVariable(global.id, live) { v -> val n = f(dr0.resolved(doc)); v.copy(points = n.points, shape = n.shape, repeats = n.repeats, loop = n.loop) } else vm.updateDriver(path, live, f = f)
}

/** Whose curve it is (its own, or a global one shared by every value curve that uses it), and the curve. */
@Composable
private fun CurveLine(path: String, dr0: ValueDriver, spec: ParamSpec, doc: AnimDoc, vm: EditorViewModel) {
    val global = Variables.of(doc, dr0.variable)?.takeIf { it.type == VarType.CURVE }
    val dr = dr0.resolved(doc); val t = loopTime(doc, vm)
    fun set(live: Boolean, f: (ValueDriver) -> ValueDriver) = setCurve(path, dr0, doc, vm, live, f)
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
    val times = dr.mode == DriveMode.MULTIPLY; val f = spec.format ?: "%.2f"; val base = Props.number(doc, path) ?: spec.default
    val (lo, hi) = Drivers.ends(doc, path, spec)
    ValueCurveGraph(
        dr.points, dr.shape, dr.repeats, t - dr.offset, if (times) "×%.2f".format(dr.gain) else f.format(hi), if (times) "×0" else f.format(lo),
        keys = doc.markers,
        keyX = { k -> ((k - dr.offset) * dr.repeats.coerceAtLeast(1)).let { it - kotlin.math.floor(it) } },
        // what the value is where the curve is at height c (0..1)
        valueText = { c -> f.format(if (times) base * c * dr.gain else lo + c * (hi - lo)) },
        onAddMarker = { vm.addMarker() }, onMarker = { id, on -> vm.updateMarker(id) { it.copy(on = on) } },
        onShape = { s -> set(false) { it.copy(shape = s) } }, loop = dr.loop, onLoop = { l -> set(false) { it.copy(loop = l) } },
    ) { pts, live -> set(live) { it.copy(points = pts) } }
    Box {
        var menu by remember { mutableStateOf(false) }
        Joined(Modifier.width(86.dp)) { Cell("Presets", Icons.Filled.KeyboardArrowDown, CURVE_TINT, false, says = "Curve presets", quiet = true) { menu = true } }
        DropdownMenu(menu, { menu = false }) {
            for ((name, pts) in ValueDriver.PRESETS) DropdownMenuItem({ Text((if (dr.points == pts) "✓ " else "") + name, fontSize = 13.sp) }, { menu = false; set(false) { it.copy(points = pts) } })
        }
    }
}

/** How often the curve plays in the loop, and where it begins. */
@Composable
private fun CurveTimes(path: String, dr0: ValueDriver, doc: AnimDoc, vm: EditorViewModel) = Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    Box(Modifier.weight(1f)) { CompactSlider("Repeats", dr0.resolved(doc).repeats.toFloat(), 1f..8f, 1f, { v -> setCurve(path, dr0, doc, vm, true) { it.copy(repeats = Math.round(v)) } }, vm::commit, "%.0f×", track = Tracks.Plain, whole = true) }
    Box(Modifier.weight(1f)) { CompactSlider("Offset", dr0.offset, 0f..1f, 0f, { v -> vm.updateDriver(path, true) { it.copy(offset = v) } }, vm::commit, "%.2f", track = Tracks.Plain) }
}
