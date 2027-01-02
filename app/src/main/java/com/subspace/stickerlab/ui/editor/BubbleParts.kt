package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.SharedFx
import com.subspace.stickerlab.ui.common.GroupEnd
import com.subspace.stickerlab.ui.common.side
import com.subspace.stickerlab.ui.common.BoxKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The colors of the bubbles' groups by what is in them. */
internal val GROUP_PLACE = BoxKind.TRANSFORM.color
internal val GROUP_LOOKS = BoxKind.COLOR.color
internal val GROUP_MOTION = BoxKind.TIME.color
internal val GROUP_PLAIN = BoxKind.AMOUNT.color

internal fun starPath() = Path().apply {
    for (k in 0 until 10) {
        val r = if (k % 2 == 0) 9.5f else 4.4f; val a = (PI * (k / 5.0 - 0.5)).toFloat()
        val x = 12f + r * cos(a); val y = 12.4f + r * sin(a)
        if (k == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** A drawing of 24 x 24. */
@Composable
internal fun Pic(size: Int = 20, draw: DrawScope.() -> Unit) = Canvas(Modifier.size(size.dp)) { scale(this.size.width / 24f, this.size.height / 24f, Offset.Zero) { draw() } }

/** What is cut away. */
private val CUT_AWAY = Color(0xFFFF8A1E)

private val LINE = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round)

/**
 * The switches of how an effect is mixed in, as small buttons, each a tile of the grid ([side]) that stands where there is room.
 * [repeat]: also the one for things that repeat past the frame (null = has none). Holding one tells what they mean ([onHelp]).
 */
@Composable
internal fun MixToggles(clip: Boolean, still: Boolean, repeat: Boolean?, depth: Boolean?, onClip: (Boolean) -> Unit, onStill: (Boolean) -> Unit, onRepeat: (Boolean) -> Unit, onDepth: (Boolean) -> Unit, onHelp: () -> Unit) {
    // the drawings show what is on now
    SquareToggle("Mask", "Mask", clip, onHelp, onClip) { ink ->
        // on: the shape stays, what is around it (orange stripes) is cut away; off: it covers everything
        Pic(20) {
            val star = starPath(); val all = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0.5f, 0.5f, 23.5f, 23.5f, androidx.compose.ui.geometry.CornerRadius(4f))) }
            if (clip) {
                clipPath(all) { for (k in 0..6) drawLine(CUT_AWAY, Offset(-14f + k * 6f, 25f), Offset(12f + k * 6f, -1f), 2.4f) }
                drawPath(star, ink); drawPath(star, ink, style = Stroke(1.5f, join = StrokeJoin.Round))
            } else {
                drawPath(all, ink.copy(alpha = 0.35f)); drawPath(star, ink, style = Stroke(1.3f, join = StrokeJoin.Round))
            }
        }
    }
    SquareToggle("Camera static", "Static", still, onHelp, onStill) { ink ->
        Pic(18) {
            drawPath(Path().apply {
                moveTo(1.5f, 7f); lineTo(1.5f, 2.5f); lineTo(6.5f, 2.5f); moveTo(17.5f, 2.5f); lineTo(22.5f, 2.5f); lineTo(22.5f, 7f)
                moveTo(22.5f, 17f); lineTo(22.5f, 21.5f); lineTo(17.5f, 21.5f); moveTo(6.5f, 21.5f); lineTo(1.5f, 21.5f); lineTo(1.5f, 17f)
                if (still) { moveTo(9f, 6f); lineTo(15f, 6f); moveTo(10f, 6f); lineTo(10f, 11f); lineTo(7.5f, 14f); lineTo(16.5f, 14f); lineTo(14f, 11f); lineTo(14f, 6f); moveTo(12f, 14f); lineTo(12f, 19f) }
                else { moveTo(6f, 12f); lineTo(18f, 12f); moveTo(8.5f, 9f); lineTo(5.5f, 12f); lineTo(8.5f, 15f); moveTo(15.5f, 9f); lineTo(18.5f, 12f); lineTo(15.5f, 15f) }
            }, ink, style = LINE)
        }
    }
    if (repeat != null) SquareToggle("Repeat elements", "Repeat", repeat, onHelp, onRepeat) { ink ->
        // the frame, and what is in it once more on each side of it
        Pic(20) {
            drawRoundRect(ink, Offset(6.5f, 4f), Size(11f, 16f), androidx.compose.ui.geometry.CornerRadius(2f), style = Stroke(1.4f))
            drawCircle(ink, 2.6f, Offset(12f, 12f))
            for (x in listOf(2.5f, 21.5f)) if (repeat) drawCircle(ink, 2.2f, Offset(x, 12f)) else drawCircle(ink.copy(alpha = 0.45f), 1.8f, Offset(x, 12f), style = Stroke(0.9f))
        }
    }
    if (depth != null) SquareToggle("Writes depth", "Depth", depth, onHelp, onDepth) { ink ->
        // panes one behind the other, fainter the further away; off: crossed out
        Pic(20) {
            for (k in 2 downTo 0) drawRoundRect(ink.copy(alpha = if (depth) 1f - k * 0.3f else 0.4f), Offset(2f + k * 5f, 9f - k * 3.5f), Size(10f, 12f), androidx.compose.ui.geometry.CornerRadius(2f), style = if (k == 0 && depth) androidx.compose.ui.graphics.drawscope.Fill else Stroke(1.4f))
            if (!depth) drawLine(ink, Offset(3f, 3f), Offset(21f, 21f), 2f, StrokeCap.Round)
        }
    }
}

/** A small switch: its picture over a [short] name; two below each other are as high as a box. Filled while it is on. */
@Composable
private fun SquareToggle(label: String, short: String, on: Boolean, onHelp: () -> Unit, onChange: (Boolean) -> Unit, draw: @Composable (Color) -> Unit) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(7.dp); val ink = if (on) c.onPrimary else c.onSurfaceVariant
    Column(
        Modifier.side(34).widthIn(max = 42.dp).fillMaxWidth().height(34.dp).clip(shape).background(if (on) c.primary else c.surfaceContainerHighest).border(1.dp, if (on) c.primary else c.outlineVariant, shape).toggleMark(on)
            .combinedClickable(onClickLabel = label, onLongClickLabel = "What do these mean?", onLongClick = onHelp) { onChange(!on) }
            .semantics(mergeDescendants = true) { contentDescription = label; role = androidx.compose.ui.semantics.Role.Switch; toggleableState = androidx.compose.ui.state.ToggleableState(on) },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        draw(ink)
        Text(short, fontSize = 9.sp, lineHeight = 10.sp, letterSpacing = 0.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.Medium, color = if (on) c.onPrimary else c.onSurface)
    }
}

/** An anchor's three "follows the transform" switches as pictures, beside [place]: which point it is. */
@Composable
internal fun FollowPictures(move: Boolean, scale: Boolean, rotate: Boolean, onChange: (Boolean, Boolean, Boolean) -> Unit) {
    @Composable
    fun one(name: String, on: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
        val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(10.dp); val ink = if (on) c.onPrimary else c.onSurfaceVariant
        Column(
            Modifier.padding(start = 3.dp).size(width = 42.dp, height = 38.dp).clip(shape).background(if (on) c.primary else c.surfaceContainerHighest).border(1.dp, if (on) c.primary else c.outlineVariant, shape).toggleMark(on)
                .clickable(onClickLabel = "Follows: $name", onClick = onClick).semantics { selected = on },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, "Follows: $name", Modifier.size(16.dp), tint = ink)
            Text(name, fontSize = 9.5.sp, lineHeight = 11.sp, maxLines = 1, color = ink)
        }
    }
    one("Move", move, Icons.Filled.OpenWith) { onChange(!move, scale, rotate) }
    one("Scale", scale, Icons.Filled.OpenInFull) { onChange(move, !scale, rotate) }
    one("Rotate", rotate, Icons.Filled.RotateRight) { onChange(move, scale, !rotate) }
}

/** A Drop shadow lies on the ground instead of behind the element: the button of its first group. */
@Composable
internal fun GroundEnd(on: Boolean, onChange: (Boolean) -> Unit) = GroupEnd(if (on) "Shadow: on the ground" else "Shadow: drop", on, { onChange(!on) }) { ink ->
    Pic(22) {
        scale(0.8f, 0.8f, Offset(12f, 2f)) { drawPath(starPath(), ink, style = Stroke(2f, join = StrokeJoin.Round)) }
        drawLine(ink, Offset(3f, 21.5f), Offset(21f, 21.5f), 2f, StrokeCap.Round)
    }
}

/** What a choice is set to, as the button of a group; a tap shows the options in the group's place ([open]). */
@Composable
internal fun ChoiceEnd(spec: ParamSpec, value: Float, open: Boolean, onOpen: () -> Unit) = GroupEnd("${spec.label}: ${pickedName(spec, value)}", open, onOpen) { ink ->
    val at = Math.round(value)
    val icon = remember(spec) { ChoiceIcons.of(spec) }?.getOrNull(at)
    if (open) Icon(Icons.Filled.Close, null, Modifier.size(18.dp), tint = ink) else if (icon != null && at > 0) icon.draw(ink) else Box(Modifier.size(18.dp).background(ink, CircleShape))
}

private val GRAD_NAMES = listOf("Own", "Across", "Middle", "Around", "Stripes", "Wheel")
private val RAINBOW = listOf(0xFFFF4D4D, 0xFFFFD84D, 0xFF4DFF7A, 0xFF4DD8FF, 0xFF8A5CFF, 0xFFFF4DB8, 0xFFFF4D4D).map { Color(it) }

/** The gradient [kind] ([SharedFx.GRAD]) of [m], to fill a button with ([filled]). */
@Composable
private fun gradientFill(m: Effect, kind: Int): (Size, Color) -> Brush {
    val own = Color(m.c((m.spec.colors.firstOrNull { !it.hidden } ?: SharedFx.gradColors[0]).key))
    val from = Color(m.c("@g1")); val to = Color(m.c("@g3")); val mid = Color(m.c("@g2")).takeIf { it.alpha > 0.05f }
    val cols = listOfNotNull(from, mid, to)
    return { s, _ ->
        val at = Offset(s.width / 2, s.height / 2)
        when (kind) {
            0 -> androidx.compose.ui.graphics.SolidColor(own)
            1 -> Brush.horizontalGradient(cols)
            2 -> Brush.radialGradient(cols, at, s.maxDimension / 2)
            3 -> Brush.sweepGradient(cols + cols.first(), at)
            4 -> Brush.horizontalGradient(RAINBOW)
            else -> Brush.sweepGradient(RAINBOW, at)
        }
    }
}

/** The gradient over an effect's colors, as the button of their group. */
@Composable
internal fun GradientEnd(m: Effect, open: Boolean, onOpen: () -> Unit) =
    GroupEnd("Gradient: ${SharedFx.param(SharedFx.GRAD)!!.options.getOrElse(m.i(SharedFx.GRAD)) { "" }}", open, onOpen) { ink ->
        if (open) Icon(Icons.Filled.Close, null, Modifier.size(18.dp), tint = ink)
        // (its own colors stand beside it already)
        else if (m.i(SharedFx.GRAD) == 0) Icon(Icons.Filled.Gradient, null, Modifier.size(20.dp), tint = ink)
        else Box(Modifier.fillMaxSize().filled(gradientFill(m, m.i(SharedFx.GRAD)), false))
    }

/** The gradients to pick from, in the place of the colors. */
@Composable
internal fun GradientPicks(m: Effect, onPick: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val names = SharedFx.param(SharedFx.GRAD)!!.options
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        GRAD_NAMES.forEachIndexed { i, short ->
            val on = m.i(SharedFx.GRAD) == i
            Column(
                Modifier.weight(1f).clickable(onClickLabel = names[i]) { onPick(i) }.semantics { selected = on; contentDescription = "Gradient: ${names[i]}" },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(8.dp)).filled(gradientFill(m, i), on))
                Text(short, fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1, overflow = TextOverflow.Clip, softWrap = false, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = c.onSurface)
            }
        }
    }
}

/** Switches between the bars and the bubbles: beside the effects' and motions' lists, to compare them. */
@Composable
internal fun BubbleSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    val ink = if (on) c.primary else c.onSurfaceVariant
    val shape = RoundedCornerShape(8.dp)
    Column(
        Modifier.size(width = 38.dp, height = 32.dp).clip(shape).border(1.dp, if (on) c.primary.copy(alpha = 0.6f) else c.outlineVariant, shape).toggleMark(on).clickable(onClickLabel = if (on) "Back to bars" else "Show boxes") { onChange(!on) }
            .semantics { selected = on; contentDescription = if (on) "Box sliders: on" else "Box sliders: off" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Pic(16) {
            drawRoundRect(ink, Offset(2.5f, 2.5f), Size(19f, 19f), androidx.compose.ui.geometry.CornerRadius(4f), style = Stroke(2f))
            if (on) drawRect(ink, Offset(3f, 12f), Size(18f, 9f))
            else for (y in listOf(8.5f, 12f, 15.5f)) drawLine(ink, Offset(7f, y), Offset(17f, y), 1.8f, StrokeCap.Round)
        }
        Text(if (on) "Boxes" else "Bars", fontSize = 9.sp, lineHeight = 11.sp, letterSpacing = 0.sp, maxLines = 1, softWrap = false, color = ink)
    }
}

/** Boxes stand together: numbers, then switches, then choices. */
internal fun bubbleOrder(list: List<ParamSpec>): List<ParamSpec> = list.sortedBy { when (it.kind) { ParamKind.FLOAT, ParamKind.INT -> 0; ParamKind.BOOL -> 1; else -> 2 } }

/** What the pictures in the boxes of effect [m] show of it: its other values, its color, whether its angle is where light comes from. */
@Composable
internal fun EffectBoxes(m: Effect, content: @Composable () -> Unit) {
    val spec = m.spec
    val ink = spec.colors.firstOrNull { !it.hidden }?.let { Color(m.c(it.key)) }?.takeIf { it.alpha > 0.5f && maxOf(it.red, it.green, it.blue) > 0.35f }?.copy(alpha = 1f)
    androidx.compose.runtime.CompositionLocalProvider(
        com.subspace.stickerlab.ui.common.LocalBubbleValue provides { k -> if (spec.param(k) != null) m.p(k) else null },
        com.subspace.stickerlab.ui.common.LocalBubbleInk provides ink, com.subspace.stickerlab.ui.common.LocalBubbleSun provides (m.type == com.subspace.stickerlab.data.EffectType.SHADOW),
        content = content,
    )
}
