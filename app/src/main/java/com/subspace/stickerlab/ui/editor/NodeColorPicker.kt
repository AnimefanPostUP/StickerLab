package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.ui.common.checker
import com.subspace.stickerlab.ui.common.drawChecker
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** The node whose card picks its color in place (a wheel or sliders under its rows). */
internal fun hasNodePicker(n: GNode) = n.type == "rgb"

/** The in-card picker's height (card dp): its tabs and its wheel / sliders. */
internal const val NODE_PICKER_H = 130f

private val PICKER_TABS = listOf("Wheel", "RGB", "HSV")

/**
 * The RGB node's color picked in its card: a hue / saturation wheel with a brightness bar, or
 * RGB / HSV sliders. It is the same value the swatch opens in the full picker (effect color
 * [NodeGraph.key] of the node's "color" input); changes are live, one undo step when the finger lifts.
 */
@Composable
internal fun NodeColorPicker(n: GNode, ed: NodeEd, m: Effect, linked: Boolean) {
    val key = NodeGraph.key(n.id, "color")
    val def = NodeLib.of(n)?.input("color")?.defColor ?: 0xFFFFFFFF.toInt()
    val color = m.colors[key] ?: def
    var tab by rememberSaveable(n.id) { mutableIntStateOf(0) }
    val hsv = remember(color) { FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) } }
    // the hue and saturation stay put while the color is black / grey (they are lost in the argb)
    var keptH by remember { androidx.compose.runtime.mutableFloatStateOf(hsv[0]) }
    var keptS by remember { androidx.compose.runtime.mutableFloatStateOf(hsv[1]) }
    val h = if (hsv[2] < 0.004f || hsv[1] < 0.004f) keptH else hsv[0]
    val s = if (hsv[2] < 0.004f) keptS else hsv[1]
    val v = hsv[2]
    val alpha = color ushr 24
    fun setArgb(c: Int, live: Boolean) = ed.setColor(key, (alpha shl 24) or (c and 0xFFFFFF), live)
    fun setAlpha(a: Float) = ed.setColor(key, ((a * 255).roundToInt().coerceIn(0, 255) shl 24) or (color and 0xFFFFFF), true)
    val solid = Color(color).copy(alpha = 1f)
    val fade = listOf(solid.copy(alpha = 0f), solid)
    fun setHsv(hh: Float, ss: Float, vv: Float, live: Boolean) {
        keptH = hh; keptS = ss
        setArgb(android.graphics.Color.HSVToColor(floatArrayOf(hh.coerceIn(0f, 359.99f), ss.coerceIn(0f, 1f), vv.coerceIn(0f, 1f))), live)
    }
    Column(
        Modifier.fillMaxWidth().height(NODE_PICKER_H.dp).padding(horizontal = 8.dp, vertical = 4.dp)
            .then(if (linked) Modifier.background(Color.Transparent) else Modifier),
    ) {
        // the tabs
        Row(Modifier.fillMaxWidth().height(20.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PICKER_TABS.forEachIndexed { i, t ->
                val on = i == tab
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp))
                        .background(if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable { tab = i },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(t, fontSize = 10.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, style = TightText,
                        color = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp)) {
            if (linked) Text("Linked: the color comes in from the wire.", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.Center))
            else when (tab) {
                0 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize2()) {
                    NodeWheel(h, s, v, Modifier.size(96.dp), { hh, ss -> setHsv(hh, ss, if (v < 0.05f) 1f else v, true) }, ed.commit)
                    // saturation alone, bottom (gray) to top (full)
                    ChannelBar("S", s, listOf(Color(v, v, v), Color(android.graphics.Color.HSVToColor(floatArrayOf(h, 1f, v)))), vertical = true, modifier = Modifier.width(22.dp).fillMaxHeight(), onChange = { setHsv(h, it, if (v < 0.05f) 1f else v, true) }, onEnd = ed.commit)
                    // brightness, bottom (black) to top (full)
                    val top = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, 1f)))
                    ChannelBar("V", v, listOf(Color.Black, top), vertical = true, modifier = Modifier.width(22.dp).fillMaxHeight(), onChange = { setHsv(h, s, it, true) }, onEnd = ed.commit)
                    // alpha, bottom (see-through) to top
                    ChannelBar("A", alpha / 255f, fade, vertical = true, checker = true, modifier = Modifier.width(22.dp).fillMaxHeight(), onChange = { setAlpha(it) }, onEnd = ed.commit)
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).checker(color).background(Color(color)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp)))
                }
                1 -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val r = (color shr 16) and 0xFF; val g = (color shr 8) and 0xFF; val b = color and 0xFF
                    fun rgb(rr: Int, gg: Int, bb: Int) = Color(android.graphics.Color.rgb(rr, gg, bb))
                    ChannelBar("R", r / 255f, listOf(rgb(0, g, b), rgb(255, g, b)), text = "$r", onChange = { setArgb(android.graphics.Color.rgb((it * 255).roundToInt(), g, b), true) }, onEnd = ed.commit)
                    ChannelBar("G", g / 255f, listOf(rgb(r, 0, b), rgb(r, 255, b)), text = "$g", onChange = { setArgb(android.graphics.Color.rgb(r, (it * 255).roundToInt(), b), true) }, onEnd = ed.commit)
                    ChannelBar("B", b / 255f, listOf(rgb(r, g, 0), rgb(r, g, 255)), text = "$b", onChange = { setArgb(android.graphics.Color.rgb(r, g, (it * 255).roundToInt()), true) }, onEnd = ed.commit)
                    ChannelBar("A", alpha / 255f, fade, text = "${(alpha / 2.55f).roundToInt()}%", checker = true, onChange = { setAlpha(it) }, onEnd = ed.commit)
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val hues = (0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f % 360f, 1f, 1f))) }
                    ChannelBar("H", h / 360f, hues, text = "${h.roundToInt()}°", onChange = { setHsv(it * 360f, s, v, true) }, onEnd = ed.commit)
                    ChannelBar("S", s, listOf(Color(v, v, v), Color(android.graphics.Color.HSVToColor(floatArrayOf(h, 1f, v)))), text = "${(s * 100).roundToInt()}%", onChange = { setHsv(h, it, v, true) }, onEnd = ed.commit)
                    ChannelBar("V", v, listOf(Color.Black, Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, 1f)))), text = "${(v * 100).roundToInt()}%", onChange = { setHsv(h, s, it, true) }, onEnd = ed.commit)
                    ChannelBar("A", alpha / 255f, fade, text = "${(alpha / 2.55f).roundToInt()}%", checker = true, onChange = { setAlpha(it) }, onEnd = ed.commit)
                }
            }
        }
    }
}

private fun Modifier.fillMaxSize2() = this.fillMaxWidth().fillMaxHeight()

/** Hue (angle) / saturation (radius) disk at brightness [v]: tap or drag to pick. */
@Composable
private fun NodeWheel(h: Float, s: Float, v: Float, modifier: Modifier, onChange: (Float, Float) -> Unit, onEnd: () -> Unit) {
    val change by rememberUpdatedState(onChange)
    val end by rememberUpdatedState(onEnd)
    fun pick(p: Offset, w: Float, hgt: Float) {
        val c = Offset(w / 2, hgt / 2)
        val r = min(w, hgt) / 2
        val d = p - c
        var ang = atan2(d.y, d.x) * 180f / PI.toFloat()
        if (ang < 0) ang += 360f
        change(ang, (hypot(d.x, d.y) / r).coerceIn(0f, 1f))
    }
    Canvas(
        modifier.claimsCanvas()
            .pointerInput(Unit) { detectTapGestures { pick(it, size.width.toFloat(), size.height.toFloat()); end() } }
            .pointerInput(Unit) {
                detectDragGestures(onDragStart = { pick(it, size.width.toFloat(), size.height.toFloat()) }, onDragEnd = { end() }, onDragCancel = { end() }) { ch, _ ->
                    ch.consume()
                    pick(ch.position, size.width.toFloat(), size.height.toFloat())
                }
            },
    ) {
        val r = min(size.width, size.height) / 2
        val c = center
        val hues = (0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f % 360f, 1f, 1f))) }
        drawCircle(Brush.sweepGradient(hues, c), r, c)
        drawCircle(Brush.radialGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), c, r), r, c)
        if (v < 1f) drawCircle(Color.Black.copy(alpha = 1f - v), r, c)
        drawCircle(Color.Gray, r, c, style = Stroke(1f * density))
        val a = h * PI.toFloat() / 180f
        val p = Offset(c.x + cos(a) * s * r, c.y + sin(a) * s * r)
        drawCircle(Color.Black, 6f * density, p, style = Stroke(2.5f * density))
        drawCircle(Color.White, 6f * density, p, style = Stroke(1.2f * density))
    }
}

/**
 * A channel (0..1) as a gradient bar with a slim handle, the node sliders' look: drag along it.
 * Horizontal ones show [label] and [text] on the bar.
 */
@Composable
private fun ChannelBar(
    label: String, value: Float, gradient: List<Color>, modifier: Modifier = Modifier.fillMaxWidth().height(22.dp),
    text: String = "", vertical: Boolean = false, checker: Boolean = false, onChange: (Float) -> Unit, onEnd: () -> Unit,
) {
    val change by rememberUpdatedState(onChange)
    val end by rememberUpdatedState(onEnd)
    val shape = RoundedCornerShape(4.dp)
    val dim = MaterialTheme.colorScheme.surface
    fun at(p: Offset, w: Float, h: Float) = (if (vertical) 1f - p.y / h else p.x / w).coerceIn(0f, 1f)
    Box(
        modifier.clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .claimsCanvas()
            .pointerInput(vertical) { detectTapGestures { change(at(it, size.width.toFloat(), size.height.toFloat())); end() } }
            .pointerInput(vertical) {
                if (vertical) detectDragGestures(onDragStart = { change(at(it, size.width.toFloat(), size.height.toFloat())) }, onDragEnd = { end() }, onDragCancel = { end() }) { ch, _ ->
                    ch.consume(); change(at(ch.position, size.width.toFloat(), size.height.toFloat()))
                } else detectHorizontalDragGestures(onDragStart = { change(at(it, size.width.toFloat(), size.height.toFloat())) }, onDragEnd = { end() }, onDragCancel = { end() }) { ch, _ ->
                    ch.consume(); change(at(ch.position, size.width.toFloat(), size.height.toFloat()))
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(Modifier.matchParentSize()) {
            if (checker) drawChecker(6.dp.toPx())
            drawRect(if (vertical) Brush.verticalGradient(gradient.reversed()) else Brush.horizontalGradient(gradient))
            val x = if (vertical) (1f - value) * size.height else value * size.width
            if (vertical) {
                drawLine(Color.Black.copy(alpha = 0.5f), Offset(0f, x), Offset(size.width, x), 3.5f * density)
                drawLine(Color.White, Offset(0f, x), Offset(size.width, x), 1.5f * density)
            } else {
                drawLine(Color.Black.copy(alpha = 0.5f), Offset(x, 0f), Offset(x, size.height), 3.5f * density)
                drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 1.5f * density)
            }
        }
        if (!vertical) {
            val halo = androidx.compose.material3.LocalTextStyle.current.copy(shadow = androidx.compose.ui.graphics.Shadow(dim, Offset.Zero, 4f))
            Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, fontSize = 10.sp, style = halo, modifier = Modifier.weight(1f))
                Text(text, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, style = halo)
            }
        }
    }
}
