package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import com.subspace.stickerlab.anim.NodeWidths
import com.subspace.stickerlab.anim.ST
import com.subspace.stickerlab.anim.Implicit
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.Sock
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.ui.common.LocalPropHost
import com.subspace.stickerlab.ui.common.freeLeast
import com.subspace.stickerlab.ui.common.freeRate
import com.subspace.stickerlab.ui.common.freeStep
import com.subspace.stickerlab.ui.common.freeTidy
import com.subspace.stickerlab.ui.common.NumberEntryDialog
import com.subspace.stickerlab.ui.common.SliderLook
import com.subspace.stickerlab.ui.common.drawSliderBar
import com.subspace.stickerlab.ui.common.awaitSliderDrag
import com.subspace.stickerlab.ui.common.sliderKindOf
import com.subspace.stickerlab.ui.common.whole
import kotlin.math.abs
import kotlin.math.roundToInt

/** Small labels without the font's extra padding, so they sit in the middle of their line. */
internal val TightText = androidx.compose.ui.text.TextStyle(
    platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.Both),
)

/**
 * The gesture that starts here is this control's: the canvas does not pan with its finger
 * ([CanvasFingers.claimed]; two fingers still pan / zoom).
 */
internal fun Modifier.claimsCanvas(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
        CanvasFingers.claimed = true
    }
}

/** A slider column's track: its width, the scale's width beside it, its left edge in the column. */
private const val TRACK_W = 22f
private const val TICKS_W = 6f
private const val TRACK_X = (NodeLayout.COL_W - TRACK_W - TICKS_W) / 2

/**
 * A card's number inputs as a bank of vertical sliders ([NodeLayout.sliders], [NodeLayout.COLS] a
 * row). Each socket sits on the card's left edge; a thin line runs behind the sliders from it to
 * its slider's track.
 */
@Composable
internal fun SliderBank(lay: NodeLayout, ed: NodeEd, m: Effect, linked: Set<String>) {
    val n = lay.n
    val exposed = ed.graph().exposed
    Box(Modifier.fillMaxWidth().height(lay.bankH.dp)) {
        Canvas(Modifier.fillMaxWidth().height(lay.bankH.dp)) {
            lay.sliders.forEachIndexed { i, s ->
                val y = (lay.sliderY(i) - lay.bankTop).dp.toPx()
                val x = (lay.column(i).x + TRACK_X).dp.toPx()
                val c = typeColor(s.type).copy(alpha = if (s.key in linked) 0.75f else 0.35f)
                drawLine(c, Offset(0f, y), Offset(x, y), 1.dp.toPx())
                drawLine(c, Offset(x, y - 3.dp.toPx()), Offset(x, y + 3.dp.toPx()), 1.5.dp.toPx())
            }
        }
        lay.sliders.forEachIndexed { i, s ->
            val o = lay.column(i)
            NodeSlider(n, s, ed, m, s.key in linked, exposed, Modifier.offset(o.x.dp, (o.y - lay.bankTop).dp))
        }
    }
}

/** A card's numbers as horizontal slider rows ([NodeLayout.hsliders]: few of them, a bank would waste room). */
@Composable
internal fun SliderRows(lay: NodeLayout, ed: NodeEd, m: Effect, linked: Set<String>) {
    val exposed = ed.graph().exposed
    Column(Modifier.fillMaxWidth().height(lay.hH.dp)) {
        for (s in lay.hsliders) NodeSlider(lay.n, s, ed, m, s.key in linked, exposed, Modifier, horizontal = true)
    }
}

/**
 * Two quick taps at one place: [onReset] with where. Takes nothing from the card (its taps, drags and the
 * buttons on it work as before); goes before the track's own drag, whose moves make it no tap.
 */
@Composable
internal fun Modifier.doubleTapReset(onReset: (Offset) -> Unit): Modifier {
    val reset by rememberUpdatedState(onReset)
    return pointerInput(Unit) {
        var lastAt = 0L
        var lastPos = Offset.Zero
        awaitEachGesture {
            val down = awaitFirstDown()
            val up = waitForUpOrCancellation()
            // a drag, a hold or a tap a button took
            if (up == null || up.uptimeMillis - down.uptimeMillis > viewConfiguration.longPressTimeoutMillis || (up.position - down.position).getDistance() > viewConfiguration.touchSlop) { lastAt = 0L; return@awaitEachGesture }
            if (lastAt > 0L && down.uptimeMillis - lastAt <= viewConfiguration.doubleTapTimeoutMillis && (down.position - lastPos).getDistance() <= 24.dp.toPx()) {
                up.consume()
                lastAt = 0L
                reset(up.position)
            } else { lastAt = up.uptimeMillis; lastPos = up.position }
        }
    }
}

/**
 * One number as a slider: vertical (its value on top, the track with its icon and a scale, its
 * name under it) or [horizontal] (a row: icon, name and value over the track). Drag along the
 * track, double tap it to reset; the value: tap for the property panel (as on the Effects sliders), double tap to reset,
 * hold to type a number. A linked input shows the link instead of its value.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun NodeSlider(n: GNode, s: Sock, ed: NodeEd, m: Effect, linked: Boolean, exposed: List<String>, modifier: Modifier, horizontal: Boolean = false) {
    val key = NodeGraph.key(n.id, s.key)
    val value = m.params[key] ?: s.def[0]
    val def = s.def[0]
    val compact = horizontal && SliderLook.compact
    val step = stepOf(n, s)
    val int = isInt(n, s)
    val host = LocalPropHost.current
    val path = Props.modParam(ed.elId, m.id, key)
    val linkedHere = host?.linked(path) == true || host?.driven(path) == true
    val shown = !linked && exposed.any { it == key }
    val sk = remember(s.label) { sliderKindOf(s.label) }
    val icon = remember(s.key, s.label) { paramIcon(s.key, s.label) }
    val primary = MaterialTheme.colorScheme.primary
    val accent = sk.tint?.let { lerp(primary, it, sk.mix) } ?: primary
    val dimColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val outline = MaterialTheme.colorScheme.outline
    val border = sk.tint?.let { lerp(MaterialTheme.colorScheme.outlineVariant, it, 0.45f) } ?: MaterialTheme.colorScheme.outlineVariant
    // a range to fill: the input's own, else one around the default (kept while dragging)
    val bounded = s.max - s.min <= 1000f && s.max > s.min
    var held by remember { mutableStateOf<ClosedFloatingPointRange<Float>?>(null) }
    // a range set in the property panel (Range) comes first
    val own = host?.range(path)
    val range = when {
        own != null && own.endInclusive > own.start -> own
        bounded -> s.min..s.max
        held != null -> held!!
        // whole numbers without a range of their own: −32 … 32 (wider when the value is outside)
        int -> intRange(s.min, s.max, value)
        else -> {
            val r = maxOf(1f, abs(def) * 4f, abs(value) * 2f)
            (if (s.min > -1000f) s.min else -r)..(if (s.max < 1000f) s.max else r)
        }
    }
    // whole numbers: its curve in steps
    val track = remember(s.key, s.label, int, range) { nodeTrack(s.key, s.label).let { if (int) it.whole(range) else it } }
    val lo = range.start; val hi = range.endInclusive
    val frac = if (hi > lo) ((value - lo) / (hi - lo)).coerceIn(0f, 1f) else 0f
    val zeroT = if (lo < 0f && hi > 0f) -lo / (hi - lo) else 0f
    val cur by rememberUpdatedState(value)
    val rangeNow by rememberUpdatedState(range)
    val free by rememberUpdatedState(host?.free(path) == true)
    var typing by remember { mutableStateOf(false) }
    // dragged out toward the scale: the value snaps to its ticks (tenths of the range), the scale lights up
    var snapping by remember { mutableStateOf(false) }
    val changed = value != def
    val labelColor = sk.tint?.let { lerp(MaterialTheme.colorScheme.onSurface, it, 0.55f) } ?: MaterialTheme.colorScheme.onSurface
    // compact: they stand on the track's picture, so with a halo in the surface color
    val textStyle = if (compact) TightText.copy(shadow = androidx.compose.ui.graphics.Shadow(dimColor, Offset.Zero, 4f)) else TightText
    // the value
    @Composable
    fun valueText() = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        if (linked) Icon(Icons.Filled.Link, "Linked", Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        else {
        // whole numbers: one down / one up beside the value
        if (int && !horizontal) IntStep(-1) { ed.setParam(key, cur - 1f, false) }
        Text(
            com.subspace.stickerlab.ui.common.withOutput(path, value) { fmt(it, shownStep(step, s.step)) } + if (linkedHere) "∿" else "", fontSize = if (compact) 10.sp else 9.sp, fontWeight = FontWeight.Medium, maxLines = 1, style = textStyle,
            fontFamily = FontFamily.Monospace, textDecoration = TextDecoration.Underline,
            color = when { bounded && (value < s.min || value > s.max) -> MaterialTheme.colorScheme.error; linkedHere -> MaterialTheme.colorScheme.tertiary; changed -> primary; else -> MaterialTheme.colorScheme.onSurface },
            // only the value takes taps: tap: the property panel, double tap: reset, hold: type a number
            // (the track drags, and resets with a double tap; compact: over the bar's whole height)
            modifier = Modifier.then(if (compact) Modifier.fillMaxHeight() else Modifier).combinedClickable(
                onDoubleClick = { ed.setParam(key, def, false) },
                onLongClick = { typing = true },
            ) {
                if (host == null) typing = true else {
                    if (key !in ed.mod().params) ed.setParam(key, cur, false)
                    host.open(path)
                }
            }.then(if (compact) Modifier.padding(start = 8.dp).wrapContentHeight(Alignment.CenterVertically) else Modifier),
        )
        if (int && !horizontal) IntStep(1) { ed.setParam(key, cur + 1f, false) }
        }
    }
    val shape = nodeCorners(4f)
    // the track: drawn as the Effects tab's (vertical: along its length, bottom to top), the handle
    // a dot and a thin needle across; drag along it
    val trackMod = Modifier.clip(shape)
        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        .then(if (sk.tint != null) Modifier.background(sk.tint.copy(alpha = sk.bg)) else Modifier)
        .drawBehind {
            if (compact) {
                drawSliderBar(track, frac, zeroT, accent, dimColor, outline, handle = !linked, ticks = snapping)
                if (linked) drawRect(dimColor.copy(alpha = 0.6f))
                return@drawBehind
            }
            val along = if (horizontal) size.width else size.height
            val across = if (horizontal) size.height else size.width
            fun paint() {
                val sz = Size(along, across)
                track.paint(this, sz, frac, zeroT, accent)
                if (track.dim) {
                    val a = minOf(frac, zeroT) * sz.width; val b = maxOf(frac, zeroT) * sz.width
                    drawRect(dimColor.copy(alpha = 0.78f), size = Size(a, sz.height))
                    drawRect(dimColor.copy(alpha = 0.78f), Offset(b, 0f), Size(sz.width - b, sz.height))
                }
                if (zeroT > 0f) drawLine(outline, Offset(zeroT * along, 0f), Offset(zeroT * along, 4.dp.toPx()), 1.dp.toPx())
                if (horizontal) for (k in 1..9) {
                    // the scale: ticks every tenth along the bottom, the middle one longer
                    val len = (if (k == 5) 5.dp.toPx() else 2.5.dp.toPx()) * (if (snapping) 1.6f else 1f)
                    drawLine(Color.White.copy(alpha = if (snapping) 1f else if (k == 5) 0.7f else 0.3f), Offset(along * k / 10f, across), Offset(along * k / 10f, across - len), 1.dp.toPx())
                }
            }
            if (horizontal) paint() else withTransform({ translate(0f, along); rotate(-90f, Offset.Zero) }) { paint() }
            if (linked) drawRect(dimColor.copy(alpha = 0.6f))
            if (!linked) {
                // in the track's own frame: t along it, the dot at one side of the needle
                val t = (frac * along).coerceIn(2.dp.toPx(), along - 2.dp.toPx())
                val d = 4.5.dp.toPx()
                fun p(at: Float, side: Float) = if (horizontal) Offset(at, across - side) else Offset(side, along - at)
                drawLine(Color.Black.copy(alpha = 0.6f), p(t, d), p(t, across), 3.dp.toPx())
                drawLine(Color.White.copy(alpha = 0.95f), p(t, d), p(t, across), 1.5.dp.toPx())
                drawCircle(Color.Black.copy(alpha = 0.7f), 3.6.dp.toPx(), p(t, d))
                drawCircle(Color.White, 2.8.dp.toPx(), p(t, d))
            }
        }
        .border(1.dp, border, shape)
        .inputMark(shown)
        .then(
            if (linked) Modifier else Modifier.claimsCanvas().doubleTapReset { ed.setParam(key, def, false) }.pointerInput(key, step, horizontal) {
                // one finger moves it almost straight away (half the slop, so a tap's wobble moves nothing; the canvas does not get the move)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // a swipe across it does not move it
                    awaitSliderDrag(down, horizontal, viewConfiguration.touchSlop / 2f) ?: return@awaitEachGesture
                    var v = cur
                    held = rangeNow
                    val rate = freeRate(cur, rangeNow.freeLeast())
                    var moved = false
                    val out = 10.dp.toPx()
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        val d = ch.positionChange()
                        if (d == Offset.Zero) continue
                        ch.consume()
                        moved = true
                        // past the track's side with the scale (vertical: right; horizontal: below)
                        snapping = if (horizontal) ch.position.y > size.height + out else ch.position.x > size.width + out
                        val rg = held ?: rangeNow
                        val span = rg.endInclusive - rg.start
                        // (freely: past a range that is only made up around the value)
                        if (free) {
                            v += if (horizontal) freeStep(rate, d.x, size.width) else freeStep(rate, -d.y, size.height)
                            if (bounded || own != null) v = v.coerceIn(minOf(rg.start, cur), maxOf(rg.endInclusive, cur))
                        } else v = (v + (if (horizontal) d.x / size.width else -d.y / size.height) * span).coerceIn(rg.start, rg.endInclusive)
                        val shown = if (snapping && span > 0f) (rg.start + ((v - rg.start) / span * 10f).roundToInt() / 10f * span).coerceIn(rg.start, rg.endInclusive)
                        else if (free && step < 1f) freeTidy(v, rate)
                        else if (step >= 1f) (v / step).roundToInt() * step else slideTidy(v, span)
                        ed.setParam(key, shown, true)
                    }
                    held = null; snapping = false
                    if (moved) ed.commit()
                }
            },
        )
    if (compact) {
        // one bar: the name and value in it (whole numbers: − and + at its ends)
        Box(modifier.fillMaxWidth().height(NodeLayout.BAR_ROW.dp).padding(start = 10.dp, end = 8.dp, top = NodeLayout.H_GAP.dp)) {
            Row(trackMod.fillMaxSize().padding(start = if (int) 3.dp else 6.dp, end = if (int) 3.dp else 6.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                if (int && !linked) { IntStep(-1) { ed.setParam(key, cur - 1f, false) }; Box(Modifier.width(4.dp)) }
                Icon(icon, null, Modifier.size(10.dp), tint = labelColor.copy(alpha = 0.8f))
                Text(intLabel(s.label, int), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = labelColor, style = textStyle,
                    modifier = Modifier.padding(start = 3.dp).weight(1f))
                valueText()
                if (int && !linked) { Box(Modifier.width(4.dp)); IntStep(1) { ed.setParam(key, cur + 1f, false) } }
            }
        }
    } else if (horizontal) {
        // a row: the name and value, the track under them
        Column(modifier.fillMaxWidth().height(NodeLayout.HROW.dp).padding(start = 10.dp, end = 8.dp, top = NodeLayout.H_GAP.dp)) {
            Row(Modifier.fillMaxWidth().height(NodeLayout.HVAL.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(10.dp), tint = labelColor.copy(alpha = 0.8f))
                Text(intLabel(s.label, int), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = labelColor, style = TightText,
                    modifier = Modifier.padding(start = 3.dp).weight(1f))
                valueText()
            }
            Box(Modifier.height(NodeLayout.H_GAP.dp))
            // whole numbers: − and + at the track's ends
            if (int && !linked) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                IntStep(-1) { ed.setParam(key, cur - 1f, false) }
                Box(trackMod.weight(1f).height(NodeLayout.HTRACK.dp))
                IntStep(1) { ed.setParam(key, cur + 1f, false) }
            } else Box(trackMod.fillMaxWidth().height(NodeLayout.HTRACK.dp))
        }
    } else Column(modifier.width(NodeLayout.COL_W.dp).height(NodeLayout.CELL.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.height(NodeLayout.VAL_H.dp), verticalAlignment = Alignment.CenterVertically) { valueText() }
        Box(Modifier.height(NodeLayout.GAP.dp))
        Row {
            Box(trackMod.size(TRACK_W.dp, NodeLayout.TRACK.dp), contentAlignment = Alignment.BottomCenter) {
                Icon(icon, null, Modifier.padding(bottom = 3.dp).size(12.dp), tint = Color.White.copy(alpha = if (linked) 0.4f else 0.9f))
            }
            // the scale: ticks every tenth, the middle one longer
            Canvas(Modifier.size(TICKS_W.dp, NodeLayout.TRACK.dp)) {
                for (k in 1..9) {
                    val y = size.height * (1f - k / 10f)
                    val len = when (k) { 5 -> 5.dp.toPx(); 1, 3, 7, 9 -> 3.5.dp.toPx(); else -> 2.dp.toPx() }
                    if (snapping) drawLine(Color.White, Offset(1.dp.toPx(), y), Offset(1.dp.toPx() + len * 1.3f, y), 1.5.dp.toPx())
                    else drawLine(outline.copy(alpha = if (k == 5) 0.9f else 0.55f), Offset(1.dp.toPx(), y), Offset(1.dp.toPx() + len, y), 1.dp.toPx())
                }
            }
        }
        Box(Modifier.height(NodeLayout.GAP.dp))
        Text(
            intLabel(s.label, int), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = labelColor, style = TightText,
            modifier = Modifier.height(NodeLayout.LABEL_H.dp).padding(horizontal = 1.dp).wrapContentHeight(Alignment.CenterVertically),
        )
    }
    if (typing) NumberEntryDialog(s.label, value, recommended = if (bounded) s.min..s.max else null) { v -> typing = false; if (v != null) ed.setParam(key, if (int) Math.round(v).toFloat() else v, false) }
}

/** A card's min / max pairs as range sliders ([NodeLayout.pairs]): one track, two handles. */
@Composable
internal fun RangeRows(lay: NodeLayout, ed: NodeEd, m: Effect, linked: Set<String>) {
    Column(Modifier.fillMaxWidth().height(lay.pairH.dp)) {
        for ((a, b) in lay.pairs) RangeSlider(lay.n, a, b, ed, m, a.key in linked, b.key in linked)
    }
}

/**
 * Min [a] and max [b] on one track: drag near a handle to move it, double tap near it to reset it. Each value on its own: tap for
 * the property panel, double tap to reset, hold to type a number. A linked one shows its link and
 * has no handle.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RangeSlider(n: GNode, a: Sock, b: Sock, ed: NodeEd, m: Effect, aLinked: Boolean, bLinked: Boolean) {
    val ka = NodeGraph.key(n.id, a.key); val kb = NodeGraph.key(n.id, b.key)
    val va = m.params[ka] ?: a.def[0]
    val vb = m.params[kb] ?: b.def[0]
    val host = LocalPropHost.current
    val primary = MaterialTheme.colorScheme.primary
    val sk = remember(a.label) { sliderKindOf(a.label) }
    val accent = sk.tint?.let { lerp(primary, it, sk.mix) } ?: primary
    // the range shown: the inputs' own, else one around both values (kept while dragging)
    var held by remember { mutableStateOf<ClosedFloatingPointRange<Float>?>(null) }
    val lo0 = minOf(a.min, b.min); val hi0 = maxOf(a.max, b.max)
    // ranges set in the property panel (Range) for either value: both together
    val owns = listOfNotNull(host?.range(Props.modParam(ed.elId, m.id, ka)), host?.range(Props.modParam(ed.elId, m.id, kb))).filter { it.endInclusive > it.start }
    val range = when {
        owns.isNotEmpty() -> owns.minOf { it.start }..owns.maxOf { it.endInclusive }
        hi0 - lo0 <= 1000f && hi0 > lo0 -> lo0..hi0
        held != null -> held!!
        isInt(n, a) -> intRange(lo0, hi0, va).let { r -> minOf(r.start, intRange(lo0, hi0, vb).start)..maxOf(r.endInclusive, intRange(lo0, hi0, vb).endInclusive) }
        else -> {
            val r = maxOf(1f, abs(a.def[0]) * 4f, abs(b.def[0]) * 4f, abs(va) * 2f, abs(vb) * 2f)
            (if (lo0 > -1000f) lo0 else -r)..(if (hi0 < 1000f) hi0 else r)
        }
    }
    val rangeNow by rememberUpdatedState(range)
    val curA by rememberUpdatedState(va); val curB by rememberUpdatedState(vb)
    var typing by remember { mutableStateOf<Sock?>(null) }
    var trackW by remember { mutableStateOf(0) }
    fun frac(v: Float) = if (range.endInclusive > range.start) ((v - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f) else 0f
    val int = isInt(n, a)
    val name = intLabel(a.label.substringBefore(' ').ifBlank { a.label }, int)
    val stepA = stepOf(n, a); val stepB = stepOf(n, b)

    @Composable
    fun value(s: Sock, key: String, v: Float, isLinked: Boolean) {
        val path = Props.modParam(ed.elId, m.id, key)
        val linkedHere = host?.linked(path) == true || host?.driven(path) == true
        if (isLinked) Icon(Icons.Filled.Link, "Linked", Modifier.size(11.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        else Text(
            com.subspace.stickerlab.ui.common.withOutput(path, v) { fmt(it, shownStep(if (s === a) stepA else stepB, s.step)) } + if (linkedHere) "∿" else "", fontSize = 9.sp, fontWeight = FontWeight.Medium, maxLines = 1, style = TightText,
            fontFamily = FontFamily.Monospace, textDecoration = TextDecoration.Underline,
            color = when { v < s.min || v > s.max -> MaterialTheme.colorScheme.error; linkedHere -> MaterialTheme.colorScheme.tertiary; v != s.def[0] -> primary; else -> MaterialTheme.colorScheme.onSurface },
            modifier = Modifier.combinedClickable(
                onDoubleClick = { ed.setParam(key, s.def[0], false) },
                onLongClick = { typing = s },
            ) {
                if (host == null) typing = s else {
                    if (key !in ed.mod().params) ed.setParam(key, v, false)
                    host.open(path)
                }
            },
        )
    }

    val shape = nodeCorners(4f)
    val dim = MaterialTheme.colorScheme.surfaceContainerLowest
    val compact = SliderLook.compact

    @Composable
    fun head(modifier: Modifier) {
        Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(name, fontSize = 9.sp, maxLines = 1, style = TightText, modifier = Modifier.weight(1f))
            value(a, ka, va, aLinked)
            Text(" – ", fontSize = 9.sp, style = TightText, color = MaterialTheme.colorScheme.onSurfaceVariant)
            value(b, kb, vb, bLinked)
        }
    }
    // compact: the name and values inside the bar; else over it
    Column(Modifier.fillMaxWidth().height(if (compact) NodeLayout.BAR_PAIR.dp else NodeLayout.PAIR_H.dp).padding(start = 10.dp, end = 8.dp, top = if (compact) NodeLayout.H_GAP.dp else 6.dp)) {
        if (!compact) {
            head(Modifier.height(14.dp))
            Box(Modifier.height(5.dp))
        }
        Box(
            Modifier.fillMaxWidth().then(if (compact) Modifier.fillMaxHeight() else Modifier.height(18.dp)).onSizeChanged { trackW = it.width }.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                .drawBehind {
                    val xa = frac(va) * size.width; val xb = frac(vb) * size.width
                    // the stretch between the two values filled (compact: quietly behind the text, strongly along the bottom)
                    if (compact) {
                        val strip = 7.dp.toPx()
                        val len = abs(xb - xa).coerceAtLeast(1f)
                        drawRect(accent.copy(alpha = 0.24f), Offset(minOf(xa, xb), 0f), Size(len, size.height - strip))
                        drawRect(accent.copy(alpha = 0.16f), Offset(0f, size.height - strip), Size(size.width, strip))
                        drawRect(accent.copy(alpha = 0.75f), Offset(minOf(xa, xb), size.height - strip), Size(len, strip))
                    } else drawRect(accent.copy(alpha = 0.55f), Offset(minOf(xa, xb), 0f), Size(abs(xb - xa).coerceAtLeast(1f), size.height))
                    if (!compact) drawRect(dim.copy(alpha = 0.35f), Offset.Zero, Size(minOf(xa, xb), size.height))
                    for ((x, isLinked) in listOf(xa to aLinked, xb to bLinked)) {
                        if (isLinked) continue
                        val cx = x.coerceIn(1.5.dp.toPx(), size.width - 1.5.dp.toPx())
                        drawLine(Color.Black.copy(alpha = 0.5f), Offset(cx, 0f), Offset(cx, size.height), 3.5.dp.toPx())
                        drawLine(Color.White, Offset(cx, 0f), Offset(cx, size.height), 1.5.dp.toPx())
                    }
                }
                .claimsCanvas()
                .doubleTapReset { p ->
                    val w = trackW
                    val takeA = when { aLinked -> false; bLinked -> true; else -> abs(p.x - frac(va) * w) <= abs(p.x - frac(vb) * w) }
                    if (!(aLinked && bLinked)) { if (takeA) ed.setParam(ka, a.def[0], false) else ed.setParam(kb, b.def[0], false) }
                }
                .pointerInput(n.id, a.key, b.key, aLinked, bLinked) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        awaitSliderDrag(down, true, viewConfiguration.touchSlop / 2f) ?: return@awaitEachGesture
                        held = rangeNow
                        val rg = rangeNow
                        val span = rg.endInclusive - rg.start
                        fun xOf(v: Float) = if (span > 0f) (v - rg.start) / span * size.width else 0f
                        // the handle nearer the finger (a linked one is not moved)
                        val takeA = when {
                            aLinked -> false; bLinked -> true
                            else -> abs(down.position.x - xOf(curA)) <= abs(down.position.x - xOf(curB))
                        }
                        if (aLinked && bLinked) { held = null; return@awaitEachGesture }
                        val s = if (takeA) a else b; val key = if (takeA) ka else kb
                        val st = if (takeA) stepA else stepB
                        var v = if (takeA) curA else curB
                        var moved = false
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            val d = ch.positionChange()
                            if (d == Offset.Zero) continue
                            ch.consume(); moved = true
                            v = (v + d.x / size.width * span).coerceIn(rg.start, rg.endInclusive)
                            ed.setParam(key, if (st >= 1f) (v / st).roundToInt() * st else slideTidy(v, span), true)
                        }
                        held = null
                        if (moved) ed.commit()
                    }
                },
        ) { if (compact) head(Modifier.padding(start = 6.dp, end = 6.dp, bottom = 7.dp).fillMaxHeight()) }
    }
    typing?.let { s ->
        val key = if (s === a) ka else kb
        NumberEntryDialog(s.label, if (s === a) va else vb, recommended = if (hi0 - lo0 <= 1000f && hi0 > lo0) s.min..s.max else null) { v -> typing = null; if (v != null) ed.setParam(key, if (int) Math.round(v).toFloat() else v, false) }
    }
}

/** Whole-number sliders without a range of their own show −[INT_SPAN] … [INT_SPAN]. */
internal const val INT_SPAN = 32f

/** The track of a whole-number slider: −32 … 32 within [min] … [max], widened to take in [value]. */
internal fun intRange(min: Float, max: Float, value: Float): ClosedFloatingPointRange<Float> {
    val lo = maxOf(min, minOf(-INT_SPAN, Math.floor(value.toDouble()).toFloat()))
    val hi = minOf(max, maxOf(INT_SPAN, Math.ceil(value.toDouble()).toFloat()))
    return if (hi > lo) lo..hi else min..max
}

/** What the numbers with a step of their own under this move by when stepped (the input's own step when that is coarser); dragged they are not snapped ([slideTidy]). */
internal const val FLOAT_SNAP = 0.05f

/** A dragged value [v] on a slider over [span] as a tidy number, finer than the finger can tell: it does not jump from step to step. */
internal fun slideTidy(v: Float, span: Float): Float {
    val q = Math.pow(10.0, kotlin.math.floor(kotlin.math.log10(span.coerceAtLeast(1e-6f) / 400.0)))
    return (Math.round(v / q) * q).toFloat()
}

/** The step the value of a slider that moves by [step] is written with: fractions with two places at least, more for an input whose [own] step is finer. */
internal fun shownStep(step: Float, own: Float = 0.01f): Float = if (step >= 1f) step else minOf(own, 0.01f)

/** Input [s] of [n] is set in whole numbers: as switched on the card ([GNode.ints]), else by its own step. */
internal fun isInt(n: GNode, s: Sock): Boolean = n.ints[s.key] ?: (s.step >= 1f)

/** Vector input [s] of [n] is set as one number (x = y = z, its value in "<key>.x"): a switch in the card's settings panel. */
internal fun isSingle(n: GNode, s: Sock): Boolean = s.type == ST.VECTOR && s.implicit == Implicit.NONE && n.ints[NodeGraph.SINGLE + s.key] == true

/** Switches vector input [s] of [n] between one number and x / y (z): back to parts, y and z take the one number. */
internal fun toggleSingle(ed: NodeEd, n: GNode, s: Sock) {
    val one = !isSingle(n, s)
    val key = NodeGraph.key(n.id, s.key)
    ed.change(false) { m, g ->
        val x = m.params["$key.x"] ?: s.def[0]
        val params = if (one) m.params else m.params + VEC_PARTS.drop(1).take(maxOf(2, NodeWidths.set(n, s.key) - 1)).map { "$key.$it" to x }
        m.copy(graph = g.copy(nodes = g.nodes.map { nn -> if (nn.id == n.id) nn.copy(ints = nn.ints + (NodeGraph.SINGLE + s.key to one)) else nn }), params = params)
    }
}

/** The names of a vector's values, as in their keys. */
internal val VEC_PARTS = listOf("x", "y", "z", "w")

/** Vector input [s] of [n] set to [count] values (2, 3 or 4): those it no longer has go back to their defaults. */
internal fun setVec(ed: NodeEd, n: GNode, s: Sock, count: Int) {
    val key = NodeGraph.key(n.id, s.key)
    val gone = VEC_PARTS.drop(count).map { "$key.$it" }.toSet()
    ed.change(false) { m, g ->
        m.copy(
            graph = g.copy(
                nodes = g.nodes.map { nn -> if (nn.id == n.id) nn.copy(ints = nn.ints - (NodeGraph.VEC3 + s.key) - (NodeGraph.VEC4 + s.key) + (if (count == 4) mapOf(NodeGraph.VEC4 + s.key to true) else if (count == 3) mapOf(NodeGraph.VEC3 + s.key to true) else emptyMap())) else nn },
                exposed = g.exposed.filterNot { it in gone },
            ),
            params = m.params - gone,
        )
    }
}

/** The step input [s] of [n] moves by: 1 as whole numbers, else [FLOAT_SNAP] (or its own, coarser, step). */
internal fun stepOf(n: GNode, s: Sock): Float = if (isInt(n, s)) 1f else if (s.step in FLOAT_SNAP..0.999f) s.step else FLOAT_SNAP

/** Switches input [s] of [n] between whole numbers and fractions (its value rounded when it becomes whole). */
internal fun toggleInt(ed: NodeEd, n: GNode, socks: List<Sock>, keys: List<String>) {
    val toInt = !isInt(n, socks.first())
    ed.change(false) { m, g ->
        val params = if (!toInt) m.params else m.params + keys.mapNotNull { k -> m.params[k]?.let { k to Math.round(it).toFloat() } }
        m.copy(graph = g.copy(nodes = g.nodes.map { nn -> if (nn.id == n.id) nn.copy(ints = nn.ints + socks.map { it.key to toInt }) else nn }), params = params)
    }
}

/** The settings panel's list of number inputs of node [id]: a switch each, whole numbers or fractions ("#" marks whole numbers on the card); vectors: how many values they have, and one number for all of them. */
@Composable
internal fun IntTogglesPanel(ed: NodeEd, id: String, socks: List<Sock>) {
    val n = ed.graph().node(id) ?: return
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)) {
        Text("WHOLE NUMBERS", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ButtonRows(socks) { s, m ->
            val key = NodeGraph.key(n.id, s.key)
            val keys = if (s.type == ST.VECTOR) VEC_PARTS.map { "$key.$it" } else listOf(key)
            ToggleButton(s.label, isInt(n, s), m) { toggleInt(ed, n, listOf(s), keys) }
        }
        // vectors: set as one number (a float, or whole with the switch above) instead of x and y
        val vecs = socks.filter { it.type == ST.VECTOR && it.implicit == Implicit.NONE }
        if (vecs.isNotEmpty()) {
            Text("VALUES", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            // (4 only where the node does something with a fourth value)
            for (s in vecs) Row(Modifier.fillMaxWidth().height(28.dp).padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(s.label, Modifier.weight(1f), fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                for (c in if (n.type in NodeWidths.WIDE) 2..4 else 2..3) ToggleButton("Vec $c", NodeWidths.set(n, s.key) == c, Modifier.weight(1f)) { setVec(ed, n, s, c) }
            }
            Text("ONE NUMBER FOR ALL", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            ButtonRows(vecs) { s, m -> ToggleButton(s.label, isSingle(n, s), m) { toggleSingle(ed, n, s) } }
        }
    }
}

/** [list] as buttons, two to a row. */
@Composable
private fun ButtonRows(list: List<Sock>, button: @Composable (Sock, Modifier) -> Unit) {
    for (pair in list.chunked(2)) Row(Modifier.fillMaxWidth().height(28.dp).padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (s in pair) button(s, Modifier.weight(1f))
        if (pair.size == 1) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
    }
}

/** A small − ([by] < 0) or + button beside a whole number's value. */
@Composable
internal fun IntStep(by: Int, onClick: () -> Unit) {
    Box(
        Modifier.size(width = 13.dp, height = 13.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (by < 0) "−" else "+", fontSize = 10.sp, fontWeight = FontWeight.Bold, style = TightText, color = MaterialTheme.colorScheme.primary)
    }
}

internal fun intLabel(label: String, int: Boolean) = if (int) "$label #" else label
