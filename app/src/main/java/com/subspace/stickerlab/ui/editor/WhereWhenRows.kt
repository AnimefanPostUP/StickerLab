package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.DirSign
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.SharedFx
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.ui.common.BUBBLE
import com.subspace.stickerlab.ui.common.LocalBubbles
import com.subspace.stickerlab.ui.common.LocalPropHost
import com.subspace.stickerlab.ui.common.PictureMenu
import com.subspace.stickerlab.ui.common.PictureToggle
import com.subspace.stickerlab.ui.common.bubble
import kotlin.math.cos
import kotlin.math.sin

private val WHERE_NAMES = listOf("All", "Edge", "Middle", "Side", "Bright", "Dark", "Color", "Point")
private val WHEN_NAMES = listOf("Always", "Once", "Bursts", "Double", "Random", "Steps")

private fun Effect.put(k: String, v: Float) = copy(params = params + (k to v))

/** Where the effect applies ([SharedFx.WHERE]): a tile for each choice with the part it means lit, as far as it is set. */
@Composable
internal fun WhereRow(spec: ParamSpec, m: Effect, path: String?, pick: (Effect) -> Unit) {
    val at = m.i(SharedFx.WHERE)
    if (LocalBubbles.current) {
        PickBubble("Where", WHERE_NAMES, spec.options, 4, at, path, round = true, { pick(m.put(SharedFx.WHERE, it.toFloat())) }) { i, lit, dim -> part(i, m, i == at, lit, dim) }
        if (at != 0) PictureToggle("All but there", m.p("@flip") > 0.5f, Icons.Filled.FlipToBack, Modifier.fillMaxWidth()) { pick(m.put("@flip", if (it) 1f else 0f)) }
        return
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Header("Where", spec.options.getOrElse(at) { "" }, path) {
            if (at != 0) Chip("Everywhere else", m.p("@flip") > 0.5f) { pick(m.put("@flip", if (m.p("@flip") > 0.5f) 0f else 1f)) }
        }
        Tiles(WHERE_NAMES, spec.options, 4, at, { pick(m.put(SharedFx.WHERE, it.toFloat())) }) { i, lit, dim -> part(i, m, i == at, lit, dim) }
    }
}

/** When in the loop it is on ([SharedFx.BEAT]): a tile for each choice with how strong it is over the loop, and the picked one large below. */
@Composable
internal fun WhenRow(spec: ParamSpec, m: Effect, path: String?, pick: (Effect) -> Unit) {
    val at = m.i(SharedFx.BEAT)
    if (LocalBubbles.current) {
        PickBubble("When", WHEN_NAMES, spec.options, 3, at, path, round = false, { pick(m.put(SharedFx.BEAT, it.toFloat())) }) { i, lit, dim -> curve(m.put(SharedFx.BEAT, i.toFloat()), 60, lit, dim) }
        if (at == 4) PictureToggle("Other moments", false, Icons.Filled.Casino, Modifier.fillMaxWidth()) { pick(m.put("@pick", ((m.i("@pick") + 1) % 100).toFloat())) }
        return
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Header("When", spec.options.getOrElse(at) { "" }, path) {
            if (at == 4) Chip("Other moments", false) { pick(m.put("@pick", ((m.i("@pick") + 1) % 100).toFloat())) }
        }
        Tiles(WHEN_NAMES, spec.options, 3, at, { pick(m.put(SharedFx.BEAT, it.toFloat())) }) { i, lit, dim -> curve(m.put(SharedFx.BEAT, i.toFloat()), 60, lit, dim) }
        // (the steps are a picture of the loop themselves)
        if (at in 1..4) {
            val c = MaterialTheme.colorScheme
            Canvas(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp).height(34.dp).clip(RoundedCornerShape(6.dp)).background(c.surfaceContainerHighest)
                    .semantics { contentDescription = "How strong it is over the loop" },
            ) {
                for (q in 1..3) drawLine(c.outlineVariant, Offset(size.width * q / 4f, 0f), Offset(size.width * q / 4f, size.height), 1f)
                curve(m, 240, c.primary, c.outlineVariant)
            }
        }
    }
}

/** The room of a [PickBubble]. */
internal const val PICK_UNITS = 1.2f

/**
 * A choice made by pictures as a bubble among others: the picked one with its name under it. A tap opens the pictures in a menu
 * that works like the blend modes' ([PictureMenu]: stays open while trying, ends with ×, a tap on the chosen one or outside); held: its panel.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PickBubble(
    title: String, names: List<String>, full: List<String>, perRow: Int, at: Int, path: String?, round: Boolean, onPick: (Int) -> Unit, draw: DrawScope.(Int, Color, Color) -> Unit,
) {
    val c = MaterialTheme.colorScheme; val host = LocalPropHost.current
    var open by remember { mutableStateOf(false) }
    val shape = if (round) CircleShape else RoundedCornerShape(12.dp)
    val says = "$title: ${full.getOrElse(at) { "" }}"
    Column(
        Modifier.bubble(PICK_UNITS).clip(RoundedCornerShape(10.dp))
            .combinedClickable(onClickLabel = "Choose", onLongClickLabel = "Property panel", onLongClick = { if (path != null) host?.open(path) }) { open = true }
            .semantics(mergeDescendants = true) { contentDescription = says },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(BUBBLE), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier.size(width = if (round) 46.dp else 54.dp, height = if (round) 46.dp else 40.dp).clip(shape).background(c.surfaceContainerLowest).border(1.5.dp, if (at != 0) c.primary else c.outline, shape)
                    .padding(6.dp).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
            ) { draw(at, if (at != 0) c.primary else c.onSurfaceVariant, c.outlineVariant) }
        }
        Text(
            names.getOrElse(at) { "" } + " ▾", fontSize = 10.5.sp, lineHeight = 11.5.sp, maxLines = 1, fontWeight = if (at != 0) FontWeight.SemiBold else FontWeight.Medium,
            color = if (at != 0) c.primary else c.onSurfaceVariant, modifier = Modifier.padding(vertical = 3.dp),
        )
        PictureMenu(open, { open = false }, names, at, says, columns = perRow, closeButton = true, draw = { i ->
            // (a layer of its own: the pictures cut parts out of each other)
            drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), androidx.compose.ui.graphics.Paint())
            val gap = 5.dp.toPx(); inset(gap, gap) { draw(i, if (i == at) c.primary else c.onSurfaceVariant, c.outlineVariant) }
            drawContext.canvas.restore()
        }, onPick = onPick)
    }
}

/** The side it starts from ("@turn"): the eight arrows; any other angle on the slider below. */
@Composable
internal fun SideArrows(m: Effect, pick: (Effect) -> Unit) {
    val now = ((m.p("@turn") % 360f) + 360f) % 360f
    val signs = (0..7).map { DirSign.Arrow(it * 45f) }
    val names = listOf("Top", "Top right", "Right", "Bottom right", "Bottom", "Bottom left", "Left", "Top left")
    ArrowCells(signs, names, { kotlin.math.abs(now - it * 45f) < 0.5f }, Modifier.fillMaxWidth()) { i -> pick(m.put("@turn", if (i <= 4) i * 45f else i * 45f - 360f)) }
}

@Composable
private fun Header(name: String, picked: String, path: String?, end: @Composable () -> Unit) {
    val host = LocalPropHost.current
    Row(Modifier.fillMaxWidth().height(28.dp).padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, fontSize = 12.sp, modifier = if (path != null && host != null) Modifier.clip(RoundedCornerShape(6.dp)).clickable { host.open(path) } else Modifier)
        Text("  $picked", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        end()
    }
}

/** A small button that stays lit while it is on. */
@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(12.dp)
    Text(
        label, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, color = if (on) c.onPrimary else c.onSurfaceVariant,
        modifier = Modifier.clip(shape).background(if (on) c.primary else c.surfaceVariant).border(1.dp, c.outlineVariant, shape)
            .clickable(onClick = onClick).semantics { selected = on }.padding(horizontal = 9.dp, vertical = 2.dp),
    )
}

/** [names] as picture tiles, [perRow] in a row; [draw] paints one with its colors for lit and not lit. */
@Composable
private fun Tiles(names: List<String>, full: List<String>, perRow: Int, at: Int, onPick: (Int) -> Unit, draw: DrawScope.(Int, Color, Color) -> Unit) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(8.dp)
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        names.indices.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { i ->
                    val sel = i == at
                    Column(
                        Modifier.weight(1f).clip(shape).background(if (sel) c.primaryContainer else c.surfaceContainerHighest)
                            .border(if (sel) 1.5.dp else 1.dp, if (sel) c.primary else c.outlineVariant, shape)
                            .clickable { onPick(i) }.semantics(mergeDescendants = true) { contentDescription = full.getOrElse(i) { names[i] }; selected = sel }
                            .padding(horizontal = 4.dp, vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // (its own layer: the pictures cut parts out of each other)
                        Canvas(Modifier.fillMaxWidth().height(26.dp).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) { draw(i, if (sel) c.primary else c.onSurfaceVariant, c.outlineVariant) }
                        Text(names[i], fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, color = if (sel) c.onPrimaryContainer else c.onSurfaceVariant)
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** How strong [m] is over the loop, filled; times it is off as a thin line. */
private fun DrawScope.curve(m: Effect, n: Int, lit: Color, dim: Color) {
    val top = 2.dp.toPx(); val low = size.height - 2.dp.toPx()
    drawLine(dim, Offset(0f, low), Offset(size.width, low), 1.dp.toPx())
    val p = Path().apply {
        moveTo(0f, low)
        for (i in 0..n) lineTo(size.width * i / n, low - (low - top) * SharedFx.strength(m, (i.toFloat() / n).coerceAtMost(0.9999f)))
        lineTo(size.width, low); close()
    }
    drawPath(p, lit.copy(alpha = 0.55f)); drawPath(p, lit, style = Stroke(1.2.dp.toPx()))
}

/** The choice [kind] of [SharedFx.WHERE] on a disc: lit where the effect is ([own]: with the values of [m], else a typical picture). */
private fun DrawScope.part(kind: Int, m: Effect, own: Boolean, lit: Color, dim: Color) {
    val r = size.minDimension / 2f; val reach = if (own) m.p("@size") else 0.5f; val soft = if (own) m.p("@soft").coerceIn(0.02f, 1f) else 0.3f
    val clear = lit.copy(alpha = 0f); val flip = own && kind != 0 && m.p("@flip") > 0.5f
    val disc = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, r)) }
    fun round(at: Offset, rad: Float) = Brush.radialGradient(0f to lit, (1f - soft) to lit, 1f to clear, center = at, radius = rad.coerceAtLeast(1f))
    fun only(b: Brush) = drawPath(disc, b)
    when (kind) {
        0 -> only(androidx.compose.ui.graphics.SolidColor(lit))
        SharedFx.EDGE -> { val i = 1f - 0.2f - reach * 0.6f; only(Brush.radialGradient(0f to clear, (i - soft * 0.2f).coerceAtLeast(0f) to clear, (i + soft * 0.2f).coerceAtMost(1f) to lit, 1f to lit, center = center, radius = r)) }
        SharedFx.MIDDLE -> only(round(center, r * (1f - reach * 0.6f)))
        SharedFx.SIDE -> {
            val a = Math.toRadians((if (own) m.p("@turn") else -90f) + 90.0); val d = Offset(cos(a).toFloat(), sin(a).toFloat()) * r; val k = reach * 2f - 1f
            only(Brush.linearGradient(listOf(lit, clear), center + d * (k - soft), center + d * (k + soft)))
        }
        // a ball with the light from the top left
        SharedFx.BRIGHT -> { drawPath(disc, dim); only(round(center + Offset(-r, -r) * 0.35f, r * (0.35f + reach * 0.7f))) }
        SharedFx.DARK -> only(androidx.compose.ui.graphics.SolidColor(lit)).also { drawPath(disc, round(center + Offset(-r, -r) * 0.35f, r * (1.35f - reach * 0.8f)), blendMode = BlendMode.DstOut) }
        SharedFx.COLOR -> {
            val c = Color(m.c("@wcolor")).copy(alpha = 1f)
            drawCircle(c, r * 0.5f, center + Offset(0f, -r * 0.45f)); drawCircle(dim, r * 0.42f, center + Offset(-r * 0.55f, r * 0.45f)); drawCircle(dim, r * 0.42f, center + Offset(r * 0.55f, r * 0.45f))
        }
        SharedFx.AROUND -> {
            val at = center + Offset(r * 0.3f, r * 0.15f); only(round(at, r * (0.25f + reach * 0.9f)))
            drawCircle(dim, r * 0.12f, at)
        }
    }
    if (flip && kind != SharedFx.COLOR) drawPath(disc, lit, blendMode = BlendMode.Xor)
    drawCircle(dim, r, style = Stroke(1.dp.toPx()), blendMode = BlendMode.SrcOver)
}
