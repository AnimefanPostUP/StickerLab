package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import com.subspace.stickerlab.ui.common.propTap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.DirSign
import com.subspace.stickerlab.data.Directions
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.ui.common.BoxKind
import com.subspace.stickerlab.ui.common.boxGround
import com.subspace.stickerlab.ui.common.kindOf
import com.subspace.stickerlab.ui.common.side
import com.subspace.stickerlab.ui.common.wordSize

/** So many options stand below each other; of more only the picked one, which opens them. */
private const val SHOWN = 4

/** More options with pictures than this open as a grid of them instead of a list with their names. */
private const val LISTED = 12

/** [signs] laid out where they point: up on top, left and right beside each other, down below; what points nowhere stands under them. */
internal fun signRows(signs: List<DirSign>): List<List<Int>> {
    fun at(deg: Int) = signs.indexOfFirst { it is DirSign.Arrow && Math.round(it.deg) == deg }.takeIf { it >= 0 }
    val lean = listOf(45, 135, 225, 315).any { at(it) != null }
    val arrows = if (lean) listOf(listOf(at(315), at(0), at(45)), listOf(at(270), at(90)), listOf(at(225), at(180), at(135))) else listOf(listOf(at(0)), listOf(at(270), at(90)), listOf(at(180)))
    val placed = arrows.map { it.filterNotNull() }.filter { it.isNotEmpty() }
    return placed + (signs.indices - placed.flatten().toSet()).chunked(2)
}

/**
 * A choice for the right lane of a group of boxes ([side]): the options below each other, directions as a small grid of arrows, many
 * options as the picked one that opens them; under them its name (its menus: [propTap] of [path]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SideChoice(spec: ParamSpec, value: Float, path: String?, onChange: (Float) -> Unit, onCommit: () -> Unit) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(9.dp)
    val at = Math.round(value)
    val signs = remember(spec) { Directions.signs(spec) }
    val rows = remember(spec) { signRows(signs) }
    val icons = LocalChoicePictures.current?.invoke(spec) ?: remember(spec) { ChoiceIcons.of(spec) }
    // (one that is no longer offered is still there where it is set)
    val shown = spec.options.indices.filter { it < spec.offered || it == at }
    var open by remember { mutableStateOf(false) }
    fun pick(i: Int) { if (i != at) { onChange(i.toFloat()); onCommit() } }
    @Composable
    fun name(text: String, ink: Color, bold: Boolean, lines: Int = 3) = Text(
        text, fontSize = wordSize(text), lineHeight = 10.sp, letterSpacing = 0.sp, maxLines = lines, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium, color = ink,
    )
    val kind = remember(spec) { kindOf(spec.label) }.color
    val high = 13 + when { signs.isNotEmpty() -> 22 * rows.size; shown.size <= SHOWN -> 23 * shown.size; else -> 37 } + if (spec.pick == null) 0 else if (spec.wide) 108 else 37
    Column(Modifier.side(high), horizontalAlignment = Alignment.CenterHorizontally) {
        val frame = Modifier.fillMaxWidth().clip(shape).background(boxGround(kind))
        when {
            signs.isNotEmpty() -> Column(frame) {
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { i ->
                            val on = i == at
                            Box(
                                Modifier.weight(1f).heightIn(min = 22.dp).background(if (on) kind else Color.Transparent).toggleMark(on).clickable { pick(i) }.semantics { contentDescription = spec.options[i]; selected = on },
                                contentAlignment = Alignment.Center,
                            ) { SignGlyph(signs[i], if (on) BoxKind.INK else c.onSurfaceVariant, Modifier.size(14.dp)) }
                        }
                    }
                }
            }
            shown.size <= SHOWN -> Column(frame) {
                shown.forEachIndexed { n, i ->
                    val on = i == at; val ink = if (on) BoxKind.INK else c.onSurfaceVariant
                    if (n > 0) HorizontalDivider(color = c.outlineVariant)
                    val fill = icons?.get(i)?.fill
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 22.dp).then(if (fill != null) Modifier.filled(fill, on, 6) else Modifier.background(if (on) kind else Color.Transparent)).toggleMark(on).clickable { pick(i) }
                            .semantics { contentDescription = spec.options[i]; selected = on }.padding(horizontal = 1.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) { if (fill == null) icons?.get(i)?.draw?.invoke(ink) ?: name(spec.options[i], ink, on) }
                }
            }
            else -> Box {
                val lit = at != Math.round(spec.default); val ink = if (lit) androidx.compose.ui.graphics.lerp(kind, c.onSurface, 0.2f) else c.onSurface
                val fill = icons?.getOrNull(at)?.fill
                Column(
                    frame.heightIn(min = 34.dp).then(fill?.let { Modifier.filled(it, false) } ?: Modifier).clickable(onClickLabel = "Choose ${spec.label}") { open = true }.semantics(mergeDescendants = true) { contentDescription = "${spec.label}: ${pickedName(spec, value)}" }.padding(2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    if (fill == null) icons?.getOrNull(at)?.draw?.invoke(ink)
                    // (over a color: on a ground of its own)
                    Box(if (fill == null) Modifier else Modifier.clip(RoundedCornerShape(5.dp)).background(c.surfaceContainerLowest.copy(alpha = 0.75f)).padding(horizontal = 2.dp)) { name(pickedName(spec, value) + " ▾", ink, lit) }
                }
                DropdownMenu(open, { open = false }) {
                    // many pictures: beside each other, and they stay while trying
                    if (icons != null && shown.size > LISTED) FlowRow(Modifier.width(290.dp).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        shown.forEach { i -> ChoiceTile(spec.options[i], i == at, { pick(i) }, icons[i]) { t -> icons[i]?.draw?.invoke(t) ?: Text(spec.options[i], Modifier.padding(horizontal = 9.dp), fontSize = 12.sp, maxLines = 1, color = t) } }
                    } else shown.forEach { i ->
                        val on = i == at
                        DropdownMenuItem(
                            text = { Text(spec.options[i], fontSize = 13.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) c.primary else c.onSurface) },
                            leadingIcon = icons?.get(i)?.let { p -> { p.draw(if (on) c.primary else c.onSurfaceVariant) } },
                            onClick = { open = false; pick(i) },
                        )
                    }
                }
            }
        }
        // (not in the menu: what they open ends with it)
        if (spec.pick != null) FlowRow(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) { PickTiles(spec, value, onChange, onCommit) }
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp)).propTap(path).padding(top = 3.dp, bottom = 1.dp), contentAlignment = Alignment.Center) {
            name(spec.label, c.onSurfaceVariant, false)
        }
    }
}
