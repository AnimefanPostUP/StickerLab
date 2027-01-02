package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Props
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Snap steps of the dial (0 = free). */
private val SNAPS = listOf(0f, 1f, 5f, 15f, 45f)

/**
 * The rotation panel for the angle at [path]: a dial to turn by touch (0° = right, clockwise),
 * snapping in steps, ±5 / ±20 buttons, reset and a quarter turn. Angles whose range is a half or
 * a whole turn wrap around; narrower ranges stop at their ends.
 */
@Composable
fun RotationPanel(path: String, doc: AnimDoc, vm: EditorViewModel) {
    val spec = Props.spec(doc, path) ?: run { Hint("This value is not an angle."); return }
    val value = Props.number(doc, path) ?: spec.default
    var snap by rememberSaveable { mutableFloatStateOf(15f) }
    val span = spec.max - spec.min
    val wraps = span >= 179f
    // a half-turn range (0..180) is a line: both ends of the needle mean the same
    val halfTurn = span in 179f..181f

    fun fit(a: Float): Float = if (wraps) {
        var v = (a - spec.min) % span
        if (v < 0f) v += span
        // keep the top end (e.g. 180 in -180..180) instead of jumping to the bottom
        if (v == 0f && a > spec.min + 1f && (a - spec.max) % span == 0f) spec.max else v + spec.min
    } else a.coerceIn(spec.min, spec.max)

    fun set(v: Float, live: Boolean) {
        vm.update { Props.setNumber(it, path, fit(v)) }
        if (!live) vm.commit()
    }
    val setNow by rememberUpdatedState<(Float, Boolean) -> Unit>({ v, live -> set(v, live) })
    val snapNow by rememberUpdatedState(snap)

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("%.0f°".format(value), fontSize = 28.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
        val accent = MaterialTheme.colorScheme.primary
        val ring = MaterialTheme.colorScheme.outline
        val face = MaterialTheme.colorScheme.surfaceContainerHighest
        Box(contentAlignment = Alignment.Center) {
            Canvas(
                Modifier.size(200.dp).pointerInput(Unit) {
                    awaitEachGesture {
                        fun angleAt(o: Offset): Float {
                            var a = Math.toDegrees(atan2((o.y - size.height / 2f).toDouble(), (o.x - size.width / 2f).toDouble())).toFloat()
                            val s = snapNow
                            if (s > 0f) a = (a / s).roundToInt() * s
                            return a
                        }
                        val down = awaitFirstDown()
                        down.consume()
                        setNow(angleAt(down.position), true)
                        while (true) {
                            val e = awaitPointerEvent()
                            val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) { ch.consume(); break }
                            setNow(angleAt(ch.position), true)
                            ch.consume()
                        }
                        setNow(Props.number(doc, path)?.let { it } ?: value, false)
                    }
                },
            ) {
                val c = Offset(size.width / 2, size.height / 2)
                val r = size.minDimension / 2 - 6.dp.toPx()
                drawCircle(face, r, c)
                drawCircle(ring, r, c, style = Stroke(1.5.dp.toPx()))
                // ticks: every 15°, longer every 45°, longest every 90°
                for (k in 0 until 24) {
                    val a = Math.toRadians(k * 15.0)
                    val len = when { k % 6 == 0 -> 14.dp.toPx(); k % 3 == 0 -> 9.dp.toPx(); else -> 5.dp.toPx() }
                    val d = Offset(cos(a).toFloat(), sin(a).toFloat())
                    drawLine(ring, c + d * (r - len), c + d * r, if (k % 6 == 0) 2.5f else 1.5f)
                }
                // the snap grid while snapping
                if (snap >= 5f) {
                    var a = 0f
                    while (a < 360f) {
                        val rad = Math.toRadians(a.toDouble())
                        drawCircle(accent.copy(alpha = 0.35f), 2.dp.toPx(), c + Offset(cos(rad).toFloat(), sin(rad).toFloat()) * (r - 20.dp.toPx()))
                        a += snap
                    }
                }
                // the needle (a line through the middle for half-turn angles)
                val rad = Math.toRadians(value.toDouble())
                val d = Offset(cos(rad).toFloat(), sin(rad).toFloat())
                val tail = if (halfTurn) c - d * (r - 10.dp.toPx()) else c
                drawLine(accent, tail, c + d * (r - 10.dp.toPx()), 4.dp.toPx())
                drawCircle(accent, 9.dp.toPx(), c + d * (r - 10.dp.toPx()))
                drawCircle(Color.White, 4.dp.toPx(), c + d * (r - 10.dp.toPx()))
                drawCircle(accent, 5.dp.toPx(), c)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(-20f, -5f, 5f, 20f).forEach { step ->
                FilledTonalButton(onClick = { set(value + step, false) }, modifier = Modifier.height(36.dp)) {
                    Text((if (step > 0) "+" else "−") + "%.0f°".format(kotlin.math.abs(step)), fontSize = 12.sp)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { set(spec.default, false) }, modifier = Modifier.height(36.dp)) { Text("Reset (%.0f°)".format(spec.default), fontSize = 12.sp) }
            OutlinedButton(onClick = { set(value + 90f, false) }, modifier = Modifier.height(36.dp)) { Text("+90°", fontSize = 12.sp) }
            OutlinedButton(onClick = { set(value - 90f, false) }, modifier = Modifier.height(36.dp)) { Text("−90°", fontSize = 12.sp) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Snap", fontSize = 12.sp, modifier = Modifier.padding(end = 2.dp))
            SNAPS.forEach { s ->
                FilterChip(snap == s, { snap = s }, label = { Text(if (s == 0f) "Off" else "%.0f°".format(s), fontSize = 11.sp) }, modifier = Modifier.height(28.dp).toggleMark(snap == s))
            }
        }
        Hint(
            "Drag around the dial to turn (0° = right, clockwise)." +
                if (!wraps) " This angle goes from %.0f° to %.0f°.".format(spec.min, spec.max) else "",
        )
    }
}
