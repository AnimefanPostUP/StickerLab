package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.subspace.stickerlab.data.VisualMod
import com.subspace.stickerlab.ui.common.LocalPropHost
import com.subspace.stickerlab.ui.common.NumberEntryDialog
import com.subspace.stickerlab.ui.common.sliderKindOf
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
internal fun SliderBank(lay: NodeLayout, ed: NodeEd, m: VisualMod, linked: Set<String>) {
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
internal fun SliderRows(lay: NodeLayout, ed: NodeEd, m: VisualMod, linked: Set<String>) {
    val exposed = ed.graph().exposed
    Column(Modifier.fillMaxWidth().height(lay.hH.dp)) {
        for (s in lay.hsliders) NodeSlider(lay.n, s, ed, m, s.key in linked, exposed, Modifier, horizontal = true)
    }
}

/**
 * One number as a slider: vertical (its value on top, the track with its icon and a scale, its
 * name under it) or [horizontal] (a row: icon, name and value over the track). Drag along the
 * track; the value: tap for the property popup (as on the Effects sliders), double tap to reset,
 * hold to type a number. A linked input shows the link instead of its value.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun NodeSlider(n: GNode, s: Sock, ed: NodeEd, m: VisualMod, linked: Boolean, exposed: List<String>, modifier: Modifier, horizontal: Boolean = false) {
    val key = NodeGraph.key(n.id, s.key)
    val value = m.params[key] ?: s.def[0]
    val def = s.def[0]
    val step = s.step
    val host = LocalPropHost.current
    val path = Props.modParam(ed.elId, m.id, key)
    val linkedHere = host?.linked(path) == true || host?.driven(path) == true
    val shown = !linked && exposed.any { it == key }
    val track = remember(s.key, s.label) { nodeTrack(s.key, s.label) }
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
    val range = when {
        bounded -> s.min..s.max
        held != null -> held!!
        else -> {
            val r = maxOf(1f, abs(def) * 4f, abs(value) * 2f)
            (if (s.min > -1000f) s.min else -r)..(if (s.max < 1000f) s.max else r)
        }
    }
    val lo = range.start; val hi = range.endInclusive
    val frac = if (hi > lo) ((value - lo) / (hi - lo)).coerceIn(0f, 1f) else 0f
    val zeroT = if (lo < 0f && hi > 0f) -lo / (hi - lo) else 0f
    val cur by rememberUpdatedState(value)
    val rangeNow by rememberUpdatedState(range)
    var typing by remember { mutableStateOf(false) }
    // dragged out toward the scale: the value snaps to its ticks (tenths of the range), the scale lights up
    var snapping by remember { mutableStateOf(false) }
    val changed = value != def
    val labelColor = sk.tint?.let { lerp(MaterialTheme.colorScheme.onSurface, it, 0.55f) } ?: MaterialTheme.colorScheme.onSurface
    // the value (and a dot: shown in the Effects tab)
    @Composable
    fun valueText() = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        if (shown) Box(Modifier.size(5.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(primary))
        if (linked) Icon(Icons.Filled.Link, "Linked", Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        else Text(
            fmt(value, step) + if (linkedHere) "∿" else "", fontSize = 9.sp, fontWeight = FontWeight.Medium, maxLines = 1, style = TightText,
            fontFamily = FontFamily.Monospace, textDecoration = TextDecoration.Underline,
            color = when { linkedHere -> MaterialTheme.colorScheme.tertiary; changed -> primary; else -> MaterialTheme.colorScheme.onSurface },
            // only the value takes taps: tap: the property popup, double tap: reset, hold: type a number
            // (the track only drags)
            modifier = Modifier.combinedClickable(
                onDoubleClick = { ed.setParam(key, def.coerceIn(s.min, s.max), false) },
                onLongClick = { typing = true },
            ) {
                if (host == null) typing = true else {
                    if (key !in ed.mod().params) ed.setParam(key, cur, false)
                    host.open(path)
                }
            },
        )
    }
    val shape = RoundedCornerShape(4.dp)
    // the track: drawn as the Effects tab's (vertical: along its length, bottom to top), the handle
    // a dot and a thin needle across; drag along it
    val trackMod = Modifier.clip(shape)
        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        .then(if (sk.tint != null) Modifier.background(sk.tint.copy(alpha = sk.bg)) else Modifier)
        .drawBehind {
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
        .then(
            if (linked) Modifier else Modifier.claimsCanvas().pointerInput(key, step, horizontal) {
                // one finger moves it straight away (no slop: the canvas does not get the move)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var v = cur
                    held = rangeNow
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
                        v = (v + (if (horizontal) d.x / size.width else -d.y / size.height) * span).coerceIn(s.min, s.max)
                        val shown = if (snapping && span > 0f) (rg.start + ((v - rg.start) / span * 10f).roundToInt() / 10f * span).coerceIn(s.min, s.max)
                        else if (step > 0f) (v / step).roundToInt() * step else v
                        ed.setParam(key, shown, true)
                    }
                    held = null; snapping = false
                    if (moved) ed.commit()
                }
            },
        )
    if (horizontal) {
        // a row: the name and value, the track under them
        Column(modifier.fillMaxWidth().height(NodeLayout.HROW.dp).padding(start = 10.dp, end = 8.dp, top = NodeLayout.H_GAP.dp)) {
            Row(Modifier.fillMaxWidth().height(NodeLayout.HVAL.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(10.dp), tint = labelColor.copy(alpha = 0.8f))
                Text(s.label, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = labelColor, style = TightText, modifier = Modifier.padding(start = 3.dp).weight(1f))
                valueText()
            }
            Box(Modifier.height(NodeLayout.H_GAP.dp))
            Box(trackMod.fillMaxWidth().height(NodeLayout.HTRACK.dp))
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
            s.label, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = labelColor, style = TightText,
            modifier = Modifier.height(NodeLayout.LABEL_H.dp).padding(horizontal = 1.dp).wrapContentHeight(Alignment.CenterVertically),
        )
    }
    if (typing) NumberEntryDialog(s.label, value) { v -> typing = false; if (v != null) ed.setParam(key, v.coerceIn(s.min, s.max), false) }
}
