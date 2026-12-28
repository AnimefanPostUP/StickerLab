package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.typeAboveKeyboard
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.OutlinedTextField
import com.subspace.stickerlab.data.VarType
import com.subspace.stickerlab.data.Variables
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.CurveShape
import com.subspace.stickerlab.data.DriveMode
import com.subspace.stickerlab.data.Drivers
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.ValueDriver
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.LabTracks
import com.subspace.stickerlab.ui.common.SectionDivider
import com.subspace.stickerlab.ui.common.Tracks
import kotlin.math.floor

private val JOINT = Color(0xFFFFB300)

/** A number that is random over the loop ([DriveMode.RANDOM]): between which values, how often a new one, how it gets there. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun RandomSection(path: String, dr: ValueDriver, doc: AnimDoc, vm: EditorViewModel) {
    val index by vm.index.collectAsState()
    val spec = Props.spec(doc, path)
    val format = spec?.format ?: "%.2f"
    val set: (Boolean, (ValueDriver) -> ValueDriver) -> Unit = { live, f -> vm.updateDriver(path, live, f) }
    CompactToggle("Random active", dr.on) { v -> set(false) { it.copy(on = v) } }
    val lo = minOf(dr.lo, dr.hi); val hi = maxOf(dr.lo, dr.hi)
    // the whole range of the setting; a value past it, or one without a range: room around what is set
    val own = androidx.compose.runtime.remember(path) { maxOf(1f, 2f * maxOf(kotlin.math.abs(lo), kotlin.math.abs(hi))) }
    val least = minOf(spec?.min ?: -own, lo); val most = maxOf(spec?.max ?: own, hi)
    Text("Between " + format.format(lo) + " and " + format.format(hi), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
    val angle = spec?.track == com.subspace.stickerlab.data.TrackHint.ANGLE
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        if (angle) AngleDial(
            "Range", Modifier.size(104.dp), Props.number(doc, path), from = lo, to = hi, onDone = vm::commit,
            onRange = { a, b -> set(true) { it.copy(lo = a, hi = b) } },
        )
        androidx.compose.material3.RangeSlider(
            lo..hi, { r -> set(true) { it.copy(lo = r.start, hi = r.endInclusive) } }, Modifier.weight(1f).height(34.dp),
            valueRange = least..most, onValueChangeFinished = vm::commit,
        )
    }
    CompactSlider("New values", dr.values.toFloat(), 2f..32f, 8f, { v -> set(true) { it.copy(values = Math.round(v)) } }, vm::commit, "%.0f / loop", track = LabTracks.Speed, whole = true)
    com.subspace.stickerlab.ui.common.ChoiceBar(listOf(CurveShape.SMOOTH, CurveShape.LINEAR, CurveShape.STEPS), { dr.shape == it }, { if (it == CurveShape.STEPS) "Jumps" else it.label }) { m -> set(false) { it.copy(shape = m) } }
    CompactSlider("Seed", dr.seed.toFloat(), 0f..99f, 1f, { v -> set(true) { it.copy(seed = Math.round(v)) } }, vm::commit, "%.0f", track = Tracks.Noise, whole = true)
    TimeOffsetRow(dr.offset, { v -> set(true) { it.copy(offset = v) } }, vm::commit)
    // the values over the loop, and where it is now
    val line = MaterialTheme.colorScheme.primary; val grid = MaterialTheme.colorScheme.outlineVariant
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp, vertical = 6.dp)) {
        val span = (dr.hi - dr.lo).let { if (kotlin.math.abs(it) < 1e-6f) 1f else it }
        for (g in 0..2) drawLine(grid, androidx.compose.ui.geometry.Offset(0f, size.height * g / 2f), androidx.compose.ui.geometry.Offset(size.width, size.height * g / 2f), 1f)
        val p = androidx.compose.ui.graphics.Path()
        for (i in 0..160) { val t = i / 160f; val y = size.height * (1f - (dr.random(t.coerceAtMost(0.9999f)) - dr.lo) / span); if (i == 0) p.moveTo(0f, y) else p.lineTo(t * size.width, y) }
        drawPath(p, line, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        val now = index / doc.output.frames.coerceAtLeast(1).toFloat() * size.width
        drawLine(line.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(now, 0f), androidx.compose.ui.geometry.Offset(now, size.height), 1.5.dp.toPx())
    }
}

/**
 * Property panel: a curve that drives the value at [path] over the loop ([ValueDriver]):
 * Multiply (slider value × curve) or Input (the curve across the slider's range). The curve is its
 * own or a global Curve variable (Inputs tab), shared by every value curve that uses it.
 * Switched on / off by the panel's Curve toggle; shows nothing while there is no curve.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DriverSection(path: String, doc: AnimDoc, vm: EditorViewModel) {
    if (!Drivers.drivable(doc, path)) return
    val dr0 = Drivers.of(doc, path) ?: return
    if (dr0.mode == DriveMode.RANDOM) { RandomSection(path, dr0, doc, vm); return }
    val global = Variables.of(doc, dr0.variable)?.takeIf { it.type == VarType.CURVE }
    val dr = dr0.resolved(doc)
    val index by vm.index.collectAsState()
    val t = index / doc.output.frames.coerceAtLeast(1).toFloat()
    val set: (Boolean, (ValueDriver) -> ValueDriver) -> Unit = { live, f -> vm.updateDriver(path, live, f) }
    // the curve itself (points, shape, repeats): the driver's own or the global variable's
    val setCurve: (Boolean, (ValueDriver) -> ValueDriver) -> Unit = { live, f ->
        if (global != null) vm.updateVariable(global.id, live) { v -> val n = f(dr); v.copy(points = n.points, shape = n.shape, repeats = n.repeats) }
        else set(live, f)
    }
    CompactToggle("Curve active", dr.on) { v -> set(false) { it.copy(on = v) } }

    // global curve: none (own), one of the Curve variables, or a new one from this curve
    Text("Curve", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
    var naming by remember(path) { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FilterChip(global == null, { vm.setDriverVariable(path, null) }, label = { Text("Own", fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
        doc.variables.filter { it.type == VarType.CURVE }.forEach { v ->
            FilterChip(
                global?.id == v.id, { vm.setDriverVariable(path, v.id) },
                label = { Text("🌐 " + v.name, fontSize = 11.sp) }, modifier = Modifier.height(28.dp),
            )
        }
        FilterChip(naming, { naming = !naming }, label = { Text("+ New global", fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
    }
    if (naming) {
        NameAndCreate(Variables.freeName(doc, VarType.CURVE), "Make global") { name -> vm.driverToVariable(path, name); naming = false }
    }
    if (global != null) Hint("Global curve \"${global.name}\": editing it here changes every value curve that uses it (also in Resources › Globals).")

    com.subspace.stickerlab.ui.common.ChoiceBar(listOf(DriveMode.MULTIPLY, DriveMode.INPUT), { dr.mode == it }, { it.label }) { m -> set(false) { it.copy(mode = m) } }
    if (dr.mode == DriveMode.MULTIPLY) {
        CompactSlider("Gain", dr.gain, 0f..4f, 1f, { v -> set(true) { it.copy(gain = v) } }, vm::commit, "×%.2f", track = LabTracks.Speed)
    }
    CompactSlider("Repeats", dr.repeats.toFloat(), 1f..8f, 1f, { v -> setCurve(true) { it.copy(repeats = Math.round(v)) } }, vm::commit, "%.0f× / loop", track = Tracks.Plain, whole = true)
    TimeOffsetRow(dr.offset, { v -> set(true) { it.copy(offset = v) } }, vm::commit)

    val spec = Props.spec(doc, path)
    val top = if (dr.mode == DriveMode.MULTIPLY) "×%.2f".format(dr.gain) else spec?.let { (it.format ?: "%.2f").format(it.max) } ?: "1"
    val bottom = if (dr.mode == DriveMode.MULTIPLY) "×0" else spec?.let { (it.format ?: "%.2f").format(it.min) } ?: "0"
    // what the value is where the curve is at height c (0..1)
    val base = Props.number(doc, path)
    val valueText: (Float) -> String = { c ->
        val f = spec?.format ?: "%.2f"
        when {
            dr.mode == DriveMode.MULTIPLY && base != null -> f.format(base * c * dr.gain)
            dr.mode == DriveMode.MULTIPLY -> "×%.2f".format(c * dr.gain)
            spec != null -> f.format(spec.min + c * (spec.max - spec.min))
            else -> "%.2f".format(c)
        }
    }
    ValueCurveGraph(
        dr.points, dr.shape, dr.repeats, t - dr.offset, top, bottom,
        keys = doc.markers,
        keyX = { k -> ((k - dr.offset) * dr.repeats.coerceAtLeast(1)).let { it - floor(it) } },
        valueText = valueText,
        onAddMarker = { vm.addMarker() }, onMarker = { id, on -> vm.updateMarker(id) { it.copy(on = on) } },
        onShape = { s -> setCurve(false) { it.copy(shape = s) } }, loop = dr.loop, onLoop = { l -> setCurve(false) { it.copy(loop = l) } },
    ) { pts, live -> setCurve(live) { it.copy(points = pts) } }

    com.subspace.stickerlab.ui.common.ChoiceBar(ValueDriver.PRESETS, { dr.points == it.second }, { it.first }) { (_, pts) -> setCurve(false) { it.copy(points = pts) } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Now: curve %.2f".format(dr.curve(t)), fontSize = 11.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        TextButton(onClick = { vm.setDriver(path, false) }, colors = DangerText()) {
            Icon(Icons.Filled.Delete, null, Modifier.size(16.dp)); Text(" Remove curve", fontSize = 12.sp)
        }
    }
    Hint(
        "Time runs → (one loop, " +
            "or one repeat); with the loop closed the end runs back into the start, so it stays seamless. The slider keeps its value: " +
            if (dr.mode == DriveMode.MULTIPLY) "the curve multiplies it (top = ×gain)." else "in Input mode it is ignored, the curve is the value.",
    )
}

/** A name field (starting as [suggested]) and a button that calls [onCreate] with the name. */
@Composable
fun NameAndCreate(suggested: String, button: String, onCreate: (String) -> Unit) {
    var name by remember(suggested) { mutableStateOf(suggested) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            name, { name = it }, singleLine = true, label = { Text("Name") },
            textStyle = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f).typeAboveKeyboard("Name", name, { name = it }),
        )
        TextButton(onClick = { onCreate(name.trim()) }) { Text(button, fontSize = 12.sp) }
    }
}

/**
 * A wrapping value curve ([points] joined by [shape], [repeats] per loop), built like the speed
 * curve: drag joints out of the Joint box (beside the graph) onto it (time → right, value ↑), drag
 * them around, drop them on the trash to delete them. Tapping the graph also puts a joint there.
 * [t] = loop time now; [top] / [bottom] = what the graph's edges mean.
 */
@Composable
fun ValueCurveGraph(
    points: List<CurvePoint>,
    shape: CurveShape,
    repeats: Int,
    t: Float,
    top: String,
    bottom: String,
    /** The scene's keys: drawn on the graph (those switched on) and listed below it. */
    keys: List<com.subspace.stickerlab.data.TimeMarker> = emptyList(),
    /** Loop time → the graph's time axis (0..1). */
    keyX: (Float) -> Float = { it },
    /** The value at curve height c (0..1), written where a key meets the curve. */
    valueText: (Float) -> String = { "%.2f".format(it) },
    onAddMarker: (() -> Unit)? = null,
    onMarker: ((String, Boolean) -> Unit)? = null,
    onShape: (CurveShape) -> Unit = {},
    loop: Boolean = true,
    onLoop: (Boolean) -> Unit = {},
    onChange: (List<CurvePoint>, Boolean) -> Unit,
) {
    var sel by remember { androidx.compose.runtime.mutableIntStateOf(-1) }
    val cur by rememberUpdatedState(points)
    val change by rememberUpdatedState(onChange)
    var editorRoot by remember { mutableStateOf(Offset.Zero) }
    var graphRoot by remember { mutableStateOf(Rect.Zero) }
    var trashRoot by remember { mutableStateOf(Rect.Zero) }
    var trashHot by remember { mutableStateOf(false) }
    var ghost by remember { mutableStateOf<Offset?>(null) }
    val density = LocalDensity.current
    val ghostPx = with(density) { 10.dp.toPx() }
    val insetPx = with(density) { GRAPH_INSET.toPx() }
    val hitPx = with(density) { 28.dp.toPx() }
    val accent = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val u = (t * repeats.coerceAtLeast(1)).let { it - floor(it) }

    fun pointAt(root: Offset): CurvePoint? {
        if (!graphRoot.contains(root)) return null
        val m = GraphMap(graphRoot.width, graphRoot.height, insetPx)
        return CurvePoint(m.u(root.x - graphRoot.left).coerceIn(0f, 0.995f), m.v(root.y - graphRoot.top).coerceIn(0f, 1f))
    }

    Box(Modifier.fillMaxWidth().onGloballyPositioned { editorRoot = it.positionInRoot() }) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                JointTrashColumn(
                    trashHot,
                    onTrashBounds = { trashRoot = it },
                    onGhost = { ghost = it },
                    onDrop = { pos -> pointAt(pos)?.let { p -> val next = (cur + p).sortedBy { it.x }; sel = next.indexOf(p); change(next, false) } },
                    // (one joint always stays)
                    onDelete = if (sel !in points.indices || points.size < 2) null else ({ val at = sel; sel = -1; change(cur.filterIndexed { i, _ -> i != at }, false) }),
                )
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Canvas(
                        Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(1.7f)
                            .clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .onGloballyPositioned { graphRoot = it.boundsInRoot() }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    down.consume()
                                    val m = GraphMap(size.width.toFloat(), size.height.toFloat(), insetPx)
                                    fun toPt(o: Offset) = CurvePoint(m.u(o.x).coerceIn(0f, 0.995f), m.v(o.y).coerceIn(0f, 1f))
                                    var work = cur
                                    // grab the joint under the finger, or put a new one there
                                    var idx = m.nearest(work, down.position, hitPx)
                                    if (idx < 0) {
                                        work = work + toPt(down.position); idx = work.lastIndex
                                        change(work, true)
                                    }
                                    var moved = false
                                    while (true) {
                                        val e = awaitPointerEvent()
                                        val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed) { ch.consume(); break }
                                        if (ch.position != ch.previousPosition) {
                                            moved = true
                                            work = work.toMutableList().also { it[idx] = toPt(ch.position).copy(type = it[idx].type, fall = it[idx].fall) }
                                            change(work, true)
                                            trashHot = trashRoot.contains(graphRoot.topLeft + ch.position)
                                        }
                                        ch.consume()
                                    }
                                    // dropped on the trash: gone (one joint always stays)
                                    val gone = trashHot && moved && work.size > 1
                                    val touched = if (gone) null else work[idx]
                                    if (gone) work = work.filterIndexed { i, _ -> i != idx }
                                    trashHot = false
                                    val next = work.sortedBy { it.x }
                                    sel = next.indexOf(touched)
                                    change(next, false)
                                }
                            },
                    ) {
                        val m = GraphMap(size.width, size.height, insetPx)
                        m.drawFrame(this, grid, rows = 2)
                        // connections in order of time
                        val sorted = points.sortedBy { it.x }
                        for (i in 0 until sorted.lastIndex) drawLine(JOINT.copy(alpha = 0.35f), m.at(sorted[i].x, sorted[i].y), m.at(sorted[i + 1].x, sorted[i + 1].y), 3f)
                        val path = Path()
                        val steps = 120
                        for (i in 0..steps) {
                            val x = i / steps.toFloat()
                            val p = m.at(x, ValueDriver.eval(points, shape, x, loop))
                            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                        }
                        drawPath(path, accent, style = Stroke(3.dp.toPx()))
                        drawLine(accent.copy(alpha = 0.4f), Offset(m.x(u), 0f), Offset(m.x(u), size.height), 2f)
                        drawCircle(accent, 5.dp.toPx(), m.at(u, ValueDriver.eval(points, shape, u, loop)))
                        points.getOrNull(sel)?.let { p -> drawCircle(accent, 12.dp.toPx(), m.at(p.x, p.y), style = Stroke(2.dp.toPx())) }
                        for (p in points) drawJoint(m.at(p.x, p.y))
                        drawMarkers(m, keys, keyX, { x -> ValueDriver.eval(points, shape, x, loop) }) { x -> valueText(ValueDriver.eval(points, shape, x, loop)) }
                    }
                }
                Column(Modifier.padding(start = 4.dp).height(120.dp), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(top, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(bottom, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (onAddMarker != null || keys.isNotEmpty()) MarkerBar(keys, onAddMarker, onMarker)
            CurveOptions(
                points.getOrNull(sel)?.type, { t -> change(points.mapIndexed { i, p -> if (i == sel) p.copy(type = t) else p }, false) },
                shape.falloff, CurveShape.entries.sortedBy { it.falloff }.map { it.falloff }, { f -> onShape(CurveShape.entries.first { it.falloff == f }) },
                loop, onLoop,
                // (the joints are kept in order of time; a closed loop's last part runs on to the first)
                left = if (sel !in points.indices || !loop && sel == 0) null else points[(sel - 1 + points.size) % points.size].fall,
                onLeft = { f -> val at = (sel - 1 + points.size) % points.size; change(points.mapIndexed { i, p -> if (i == at) p.copy(fall = f) else p }, false) },
                right = if (!loop && sel == points.lastIndex) null else points.getOrNull(sel)?.fall,
                onRight = { f -> change(points.mapIndexed { i, p -> if (i == sel) p.copy(fall = f) else p }, false) },
            )
            Text(
                "Drag joints from the box onto the graph (or tap it); they join in order of time. Drag them to shape the curve, " +
                    "onto the trash to delete." + if (loop) " The end runs back into the start." else "",
                fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp),
            )
        }
        ghost?.let { g ->
            Box(
                Modifier.offset { IntOffset((g.x - editorRoot.x - ghostPx).roundToInt(), (g.y - editorRoot.y - ghostPx).roundToInt()) }
                    .size(20.dp).clip(CircleShape).background(Color.White).border(3.dp, JOINT, CircleShape),
            )
        }
    }
}
