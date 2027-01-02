package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import com.subspace.stickerlab.ui.common.Touch
import com.subspace.stickerlab.ui.common.dragOn
import com.subspace.stickerlab.ui.common.restFirst
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import com.subspace.stickerlab.ui.common.propTap
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.Curves
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ParticleSpecs
import kotlin.math.hypot

/**
 * One random value of the particles ([ParticleSpecs.Randomizer]): its range (from – to, a slider
 * with two handles) and how the values spread over it: a distribution curve (presets or drawn).
 * The strip under it shows where 40 particles would land.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RandomizerControl(el: Element, rz: ParticleSpecs.Randomizer, vm: EditorViewModel) {
    val (lo0, hi0) = rz.range(el)
    val lo = minOf(lo0, hi0).coerceIn(rz.min, rz.max)
    val hi = maxOf(lo0, hi0).coerceIn(rz.min, rz.max)
    val pts = el.particleDist[rz.key]?.takeIf { it.size >= 2 }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)).padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // a setting that is random: the die makes it one value again
            if (rz.key in ParticleSpecs.RANDOM_FIELDS) RandomButton(true, rz.label) { vm.editSel { ParticleSpecs.setRandom(it, rz.key, false) } }
            else Icon(Icons.Filled.Casino, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            Text(" Random: " + rz.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1)
            // the ends: tapped, the property panel (link, make an input, curve…)
            val host = com.subspace.stickerlab.ui.common.LocalPropHost.current
            @Composable
            fun end(key: String, v: Float) {
                val path = com.subspace.stickerlab.data.Props.particle(el.id, key)
                val marks = (if (host?.linked(path) == true) "⛓" else "") + (if (host?.input(path) == true) "📌" else "") + (if (host?.driven(path) == true) "∿" else "")
                Text(
                    rz.format.format(v) + marks, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary,
                    textDecoration = if (host != null) androidx.compose.ui.text.style.TextDecoration.Underline else null,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).propTap(path).padding(horizontal = 2.dp),
                )
            }
            val loFirst = lo0 <= hi0
            end(if (loFirst) rz.loKey else rz.hiKey, lo)
            Text(" – ", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            end(if (loFirst) rz.hiKey else rz.loKey, hi)
        }
        fun setRange(a: Float, b: Float) = vm.editSel(live = true) { it.copy(particles = it.particles + (rz.loKey to a) + (rz.hiKey to b)) }
        val angle = rz.format.endsWith("°") && rz.key != "hueR"
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (angle) AngleDial(
                rz.label, Modifier.size(104.dp), null, from = lo, to = hi, shares = remember(pts) { spreadOver(pts) }, onDone = vm::commit,
                onRange = { a, b -> setRange(a.coerceIn(rz.min, rz.max), b.coerceIn(rz.min, rz.max)) },
            )
            Column(Modifier.weight(1f)) {
                RangeSlider(
                    value = lo..hi, onValueChange = { r -> setRange(r.start, r.endInclusive) }, onValueChangeFinished = vm::commit,
                    valueRange = rz.min..rz.max, modifier = Modifier.fillMaxWidth().height(30.dp),
                )
                // where the particles land: 40 even steps through the curve, as ticks over the range
                val tick = MaterialTheme.colorScheme.primary
                val track = MaterialTheme.colorScheme.outlineVariant
                Canvas(Modifier.fillMaxWidth().height(10.dp).padding(horizontal = 10.dp)) {
                    val f = pts?.let { p -> Curves.spline(p.map { Curves.Pt(it.x, it.y) }) }
                    val span = (rz.max - rz.min).takeIf { it > 0f } ?: 1f
                    drawLine(track, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1f)
                    for (i in 0 until 40) {
                        val u = (i + 0.5f) / 40f
                        val v = lo + (hi - lo) * (f?.invoke(u) ?: u)
                        val x = (v - rz.min) / span * size.width
                        drawLine(tick.copy(alpha = 0.7f), Offset(x, 0f), Offset(x, size.height), 2f)
                    }
                }
                DistributionButton(el, rz.key, vm, Modifier.padding(top = 4.dp))
            }
        }
        DistributionCurve(el, rz.key, vm)
    }
}

/** The die beside a setting: every particle gets a random value of its own ([on]) or all the same. */
@Composable
internal fun RandomButton(on: Boolean, label: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(if (on) c.primary else c.primary.copy(alpha = 0.1f)).toggleMark(on).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Filled.Casino, if (on) "One $label for all" else "Random $label", Modifier.size(17.dp), tint = if (on) c.onPrimary else c.primary) }
}

private fun distKey(key: String) = "ps/dist/$key"
private const val OWN_CURVE = "Own curve"

/** Which ready-made distribution [key] of [el] has; past the last one = a curve of its own. */
private fun distAt(el: Element, key: String): Int {
    val pts = el.particleDist[key]?.takeIf { it.size >= 2 } ?: ParticleSpecs.DISTRIBUTIONS[0].second
    return ParticleSpecs.DISTRIBUTIONS.indexOfFirst { it.second == pts }.let { if (it < 0) ParticleSpecs.DISTRIBUTIONS.size else it }
}

/** How the random values [key] spread over their range: the curve as a small picture; a tap opens the menu of them. */
@Composable
internal fun DistributionButton(el: Element, key: String, vm: EditorViewModel, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    var open by remember { androidx.compose.runtime.mutableStateOf(false) }
    val at = distAt(el, key)
    val names = ParticleSpecs.DISTRIBUTIONS.map { it.first } + OWN_CURVE
    val drawn = com.subspace.stickerlab.ui.common.Folds.isOpen(distKey(key), false)
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.12f)).clickable(onClickLabel = "Distribution") { open = true }.padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(Modifier.size(width = 34.dp, height = 22.dp)) { distribution(el.particleDist[key] ?: ParticleSpecs.DISTRIBUTIONS[0].second, color) }
            Text(names[if (drawn) names.lastIndex else at], Modifier.weight(1f).padding(horizontal = 5.dp), fontSize = 11.sp, maxLines = 1, color = color)
            Icon(Icons.Filled.ArrowDropDown, "Distribution", Modifier.size(18.dp), tint = color)
        }
        com.subspace.stickerlab.ui.common.PictureMenu(
            open, { open = false }, names, if (drawn) names.lastIndex else at, "Distribution", columns = 3,
            note = "Which values of the range come more often: steep parts of the curve = few, flat parts = many.",
            draw = { i ->
                val p = ParticleSpecs.DISTRIBUTIONS.getOrNull(i)?.second ?: el.particleDist[key] ?: ParticleSpecs.DISTRIBUTIONS[0].second
                distribution(p, Color(0xFFB39DFF))
            },
        ) { i ->
            com.subspace.stickerlab.ui.common.Folds.set(distKey(key), i == names.lastIndex)
            if (i < names.lastIndex) vm.editSel { it.copy(particleDist = if (i == 0) it.particleDist - key else it.particleDist + (key to ParticleSpecs.DISTRIBUTIONS[i].second)) }
        }
    }
}

/** The curve of [p], and at the side how many values come out where. */
internal fun DrawScope.distribution(p: List<CurvePoint>, color: Color) {
    val pad = 3.dp.toPx(); val w = size.width - 2 * pad; val h = size.height - 2 * pad
    val shares = spreadOver(p, 12)
    shares.forEachIndexed { i, v -> drawRect(color.copy(alpha = 0.3f), Offset(pad, pad + h * (11 - i) / 12f), androidx.compose.ui.geometry.Size(w * 0.45f * v, h / 12f - 0.5f)) }
    val f = Curves.spline(p.map { Curves.Pt(it.x, it.y) })
    val line = Path().apply { for (i in 0..30) { val x = i / 30f; val y = 1f - f(x).coerceIn(0f, 1f); if (i == 0) moveTo(pad, pad + y * h) else lineTo(pad + x * w, pad + y * h) } }
    drawPath(line, color, style = Stroke(1.8.dp.toPx()))
}

/** The curve to draw by hand, while [DistributionButton] says it is one of its own. */
@Composable
internal fun DistributionCurve(el: Element, key: String, vm: EditorViewModel) {
    if (!com.subspace.stickerlab.ui.common.Folds.isOpen(distKey(key), false) && distAt(el, key) < ParticleSpecs.DISTRIBUTIONS.size) return
    DistributionGraph(el.particleDist[key]?.takeIf { it.size >= 2 } ?: ParticleSpecs.DISTRIBUTIONS[0].second, { p, live -> vm.editSel(live) { it.copy(particleDist = it.particleDist + (key to p)) } }, vm::commit)
    Hint("Across: a random number (even); up: where in the range it lands. Flat parts = many particles there, steep parts = few. Tap to add a point, drag to move, double-tap to remove.")
}

/** The name and value over a dial (tap: the property panel of [path]). */
@Composable
private fun DialTitle(label: String, value: String, path: String) {
    val host = com.subspace.stickerlab.ui.common.LocalPropHost.current
    val marks = (if (host?.linked(path) == true) "⛓" else "") + (if (host?.input(path) == true) "📌" else "") + (if (host?.driven(path) == true) "∿" else "")
    Row(Modifier.clip(RoundedCornerShape(5.dp)).propTap(path).padding(horizontal = 4.dp, vertical = 1.dp)) {
        Text("$label ", fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text(value + marks, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)
    }
}

/** Angle setting [key] of the particles on a circle: one for all, or (the die) a range with its distribution. */
@Composable
internal fun ParticleAngle(el: Element, key: String, vm: EditorViewModel, modifier: Modifier = Modifier) {
    val spec = ParticleSpecs.param(key) ?: return
    val rz = ParticleSpecs.randomField(el, key)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        val path = com.subspace.stickerlab.data.Props.particle(el.id, key)
        val dial = Modifier.fillMaxWidth().height(128.dp)
        if (rz == null) {
            DialTitle(spec.label, "%.0f°".format(el.particle(key)), path)
            AngleDial(spec.label, dial, el.particle(key), { v -> vm.editSel(live = true) { it.copy(particles = it.particles + (key to wrapAngle(v, spec.min, spec.max))) } }, onDone = vm::commit)
        } else {
            val (a, b) = rz.range(el).let { (x, y) -> minOf(x, y) to maxOf(x, y) }
            DialTitle(spec.label, "%.0f° – %.0f°".format(a, b), com.subspace.stickerlab.data.Props.particle(el.id, rz.loKey))
            AngleDial(
                spec.label, dial, null, from = a, to = b, shares = remember(el.particleDist[key]) { spreadOver(el.particleDist[key]) }, onDone = vm::commit,
                onRange = { x, y -> vm.editSel(live = true) { it.copy(particles = it.particles + (rz.loKey to x) + (rz.hiKey to y)) } },
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            RandomButton(rz != null, spec.label) { vm.editSel { ParticleSpecs.setRandom(it, key, rz == null) } }
            if (rz != null) DistributionButton(el, key, vm, Modifier.weight(1f))
            else Text("One for all", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Where the particles fly and how far they fan out, each on its circle; both with a distribution. */
@Composable
internal fun DirectionDials(el: Element, vm: EditorViewModel) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ParticleAngle(el, "direction", vm, Modifier.weight(1f))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val spread = el.particle("spread")
            val mid = ParticleSpecs.randomField(el, "direction")?.range(el)?.let { (a, b) -> (a + b) / 2f } ?: el.particle("direction")
            DialTitle("Spread", "%.0f°".format(spread), com.subspace.stickerlab.data.Props.particle(el.id, "spread"))
            AngleDial(
                "Spread", Modifier.fillMaxWidth().height(128.dp), mid, from = mid - spread / 2f, to = mid + spread / 2f, together = false,
                shares = remember(el.particleDist["spread"]) { spreadOver(el.particleDist["spread"]) }, onDone = vm::commit,
                // (both ends move, mirrored: the one dragged says how wide)
                onRange = { a, b ->
                    val half = if (b - mid == spread / 2f) mid - a else b - mid
                    vm.editSel(live = true) { it.copy(particles = it.particles + ("spread" to (2f * half).roundToInt().toFloat().coerceIn(0f, 360f))) }
                },
            )
            DistributionButton(el, "spread", vm)
        }
    }
    DistributionCurve(el, "spread", vm)
    if (ParticleSpecs.randomField(el, "direction") != null) DistributionCurve(el, "direction", vm)
}

/**
 * A distribution curve (0..1 → 0..1, never falling back: points keep their order): tap to add
 * a point, drag to move one, double-tap to remove it (not the two ends, which stay at 0 and 1 across).
 */
@Composable
fun DistributionGraph(points: List<CurvePoint>, onPoints: (List<CurvePoint>, Boolean) -> Unit, commit: () -> Unit) {
    val cur by rememberUpdatedState(points.sortedBy { it.x })
    val hitR = with(LocalDensity.current) { 16.dp.toPx() }
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val dot = MaterialTheme.colorScheme.onSurface
    var drag by remember { mutableIntStateOf(-1) }
    fun near(p: List<CurvePoint>, o: Offset, w: Float, h: Float): Int =
        p.indices.minByOrNull { hypot(p[it].x * w - o.x, (1f - p[it].y) * h - o.y) }?.takeIf { hypot(p[it].x * w - o.x, (1f - p[it].y) * h - o.y) < hitR } ?: -1
    Canvas(
        Modifier.fillMaxWidth().height(120.dp).padding(horizontal = 10.dp, vertical = 6.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { o ->
                        val p = cur
                        val i = near(p, o, size.width.toFloat(), size.height.toFloat())
                        if (i > 0 && i < p.size - 1) onPoints(p.filterIndexed { k, _ -> k != i }, false)
                    },
                    onTap = { o ->
                        val p = cur
                        if (near(p, o, size.width.toFloat(), size.height.toFloat()) >= 0 || p.size >= 8) return@detectTapGestures
                        val x = (o.x / size.width).coerceIn(0.01f, 0.99f)
                        val y = (1f - o.y / size.height).coerceIn(0f, 1f)
                        onPoints((p + CurvePoint(x, y)).sortedBy { it.x }, false)
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val before = cur
                    val i = near(before, down.position, size.width.toFloat(), size.height.toFloat())
                    if (i < 0 || restFirst(down) != Touch.DRAG) return@awaitEachGesture
                    drag = i
                    val swiped = dragOn(down) { at ->
                        val p = cur.toMutableList()
                        if (i !in p.indices) return@dragOn
                        val y = (1f - at.y / size.height).coerceIn(0f, 1f)
                        // the ends stay at the left and right edge; the others between their neighbors
                        val x = when (i) {
                            0 -> 0f
                            p.lastIndex -> 1f
                            else -> (at.x / size.width).coerceIn(p[i - 1].x + 0.01f, p[i + 1].x - 0.01f)
                        }
                        p[i] = CurvePoint(x, y)
                        onPoints(p, true)
                    }
                    drag = -1
                    // (a quick short swipe was meant for the list: as it was)
                    if (swiped) onPoints(before, true)
                    commit()
                }
            },
    ) {
        val w = size.width; val h = size.height
        for (k in 0..4) {
            val g = k / 4f
            drawLine(grid, Offset(g * w, 0f), Offset(g * w, h), 1f)
            drawLine(grid, Offset(0f, g * h), Offset(w, g * h), 1f)
        }
        val f = Curves.spline(cur.map { Curves.Pt(it.x, it.y) })
        val path = Path()
        for (s in 0..60) {
            val x = s / 60f
            val px = x * w; val py = (1f - f(x)) * h
            if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(path, line, style = Stroke(3f))
        cur.forEachIndexed { i, p ->
            drawCircle(if (i == drag) line else dot, 7f, Offset(p.x * w, (1f - p.y) * h))
        }
        // the even line, for comparison
        drawLine(grid.copy(alpha = 0.8f), Offset(0f, h), Offset(w, 0f), 1f)
    }
}
