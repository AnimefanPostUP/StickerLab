package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.subspace.stickerlab.anim.AnimSheets
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.Ids
import com.subspace.stickerlab.data.ParticleLayer
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.ParticleStack
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.HueRow
import com.subspace.stickerlab.ui.common.LabTracks
import com.subspace.stickerlab.ui.common.Tracks
import kotlin.math.roundToInt

/**
 * The shapes a particle is put together from: the finished particle as a picture on which the picked shape is dragged into
 * place, and the list of them (the top one is in front), each with its blend mode, dragged by the grip into another order.
 */
@Composable
internal fun ParticleShapeList(el: Element, doc: AnimDoc, vm: EditorViewModel, imageThumbs: Map<String, ImageBitmap>, onColor: ColorOpener) {
    val scheme = MaterialTheme.colorScheme
    val layers = ParticleStack.of(el)
    var picked by remember(el.id) { mutableStateOf<String?>(null) }
    val sel = layers.firstOrNull { it.id == picked } ?: layers.last()
    val made = particlePictures(el, doc, imageThumbs)
    val color = remember(made) { blendColors(el, doc).first() }
    val now by rememberUpdatedState(sel)
    // the finished particle: 1.6 radii to each side
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val whole = remember(made) { made.of(color, 96) }
        Canvas(
            Modifier.size(116.dp).clip(RoundedCornerShape(10.dp)).background(BEHIND).pointerInput(el.id) {
                var at = Offset.Zero
                detectDragGestures(onDragStart = { at = Offset(now.x, now.y) }, onDragEnd = { vm.commit() }, onDragCancel = { vm.commit() }) { c, d ->
                    c.consume()
                    at += d / (size.width / (2 * VIEW))
                    val id = now.id
                    vm.editSel(live = true) { e -> ParticleStack.update(e, id) { it.copy(x = at.x.coerceIn(-1.5f, 1.5f), y = at.y.coerceIn(-1.5f, 1.5f)) } }
                }
            },
        ) {
            val r = size.width / (2 * VIEW)
            val k = r / 96f
            fitPicture(whole, share = whole.width * k / size.width)
            // where the picked one is
            drawCircle(Color.White.copy(alpha = 0.55f), r * sel.size, Offset(size.width / 2 + sel.x * r, size.height / 2 + sel.y * r), style = Stroke(1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${layers.size} shapes make up a particle. Drag on the picture to place the picked one.", fontSize = 11.sp, lineHeight = 13.sp, color = scheme.onSurfaceVariant)
            AddShapeButton(vm, layers.size) { picked = it }
        }
    }
    val heights = remember { HashMap<String, Int>() }
    var dragged by remember { mutableStateOf<String?>(null) }
    var off by remember { mutableFloatStateOf(0f) }
    val order by rememberUpdatedState(layers.map { it.id })
    layers.reversed().forEach { l ->
        key(l.id) {
            val on = l.id == sel.id
            Column(
                Modifier.zIndex(if (dragged == l.id) 1f else 0f).graphicsLayer { if (dragged == l.id) { translationY = off; shadowElevation = 12f } }
                    .onSizeChanged { heights[l.id] = it.height }.padding(vertical = 2.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (on) scheme.secondaryContainer else scheme.surfaceContainerHighest)
                    .border(1.dp, if (on) scheme.primary else scheme.outlineVariant, RoundedCornerShape(10.dp)).padding(horizontal = 4.dp),
            ) {
                Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        Modifier.size(width = 26.dp, height = 44.dp).pointerInput(l.id) {
                            detectHandleDrag(0L, { dragged = l.id; off = 0f }, { dragged = null; vm.commit() }, { dragged = null; vm.commit() }) { c, d ->
                                c.consume()
                                off += d.y
                                // over the middle of the next one: they change places (up the list = further in front)
                                val at = order.indexOf(l.id); val up = off < 0f
                                val other = order.getOrNull(if (up) at + 1 else at - 1) ?: return@detectHandleDrag
                                val h = heights[other] ?: return@detectHandleDrag
                                if (kotlin.math.abs(off) > h / 2f) {
                                    vm.editSel(live = true) { ParticleStack.move(it, at, if (up) at + 1 else at - 1) }
                                    off += if (up) h else -h
                                }
                            }
                        },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.DragIndicator, "Drag ${name(el, l)}", Modifier.size(20.dp), tint = scheme.onSurfaceVariant) }
                    val pic = remember(made, l) {
                        // alone and upright in the middle, in its own color
                        val only = l.copy(on = true, x = 0f, y = 0f, size = 1f, opacity = 1f, blend = 0)
                        made.of(color, 32, el.copy(particleLayers = if (l.id.isEmpty()) listOf(only) else listOf(ParticleLayer(on = false), only)))
                    }
                    Canvas(Modifier.size(38.dp).clip(RoundedCornerShape(7.dp)).background(BEHIND).clickable(onClickLabel = "Change this shape") { picked = l.id; vm.openShapeMenu(if (anim(el, l) > 0) 2 else 0, l.id) }) {
                        fitPicture(pic, alpha = if (l.on) 1f else 0.35f)
                    }
                    Row(Modifier.weight(1f).height(44.dp).clickable { picked = l.id }, verticalAlignment = Alignment.CenterVertically) {
                        Text(name(el, l), Modifier.weight(1f, fill = false), fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(if (on) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
                    }
                    // (the one at the back has nothing under it)
                    if (l.id != layers.first().id) Box {
                        var open by remember { mutableStateOf(false) }
                        com.subspace.stickerlab.ui.common.BlendButton(ParticleStack.BLENDS.getOrElse(l.blend) { ParticleStack.BLENDS[0] }.first, scheme.primary, "Blend of ${name(el, l)}") { open = !open }
                        val previews = if (!open) null else remember(made, l) {
                            ParticleStack.BLENDS.indices.associateWith { i ->
                                val p = made.of(color, 32, ParticleStack.update(el, l.id) { it.copy(blend = i, on = true) })
                                painter { fitPicture(p) }
                            }
                        }
                        com.subspace.stickerlab.ui.common.BlendMenu(
                            open, { open = false }, ParticleStack.BLENDS.map { it.first }, l.blend, "Blend over the shapes under it", previews = previews, showPreviews = true,
                        ) { i -> vm.editSel { ParticleStack.update(it, l.id) { x -> x.copy(blend = i) } } }
                    }
                    Small(if (l.on) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, if (l.on) "Hide ${name(el, l)}" else "Show ${name(el, l)}") {
                        vm.editSel { ParticleStack.update(it, l.id) { x -> x.copy(on = !x.on) } }
                    }
                    Small(Icons.Filled.Delete, "Delete ${name(el, l)}") { vm.editSel { ParticleStack.remove(it, l.id) } }
                }
                if (on && dragged == null) {
                    @Composable
                    fun slide(label: String, v: Float, range: ClosedFloatingPointRange<Float>, default: Float, format: String, track: com.subspace.stickerlab.ui.common.SliderTrack, f: (ParticleLayer, Float) -> ParticleLayer) =
                        CompactSlider(label, v, range, default, { n -> vm.editSel(live = true) { ParticleStack.update(it, l.id) { x -> f(x, n) } } }, vm::commit, format, track = track)
                    slide("Size", l.size, 0.05f..2f, 1f, "×%.2f", Tracks.Width) { x, n -> x.copy(size = n) }
                    slide("Opacity", l.opacity, 0f..1f, 1f, "%.2f", Tracks.Overlay) { x, n -> x.copy(opacity = n) }
                    slide("Rotation", l.turn, -180f..180f, 0f, "%.0f°", LabTracks.Angle) { x, n -> x.copy(turn = n) }
                    val picture = anim(el, l) > 0 || (l.id.isEmpty() && el.particle("shape").roundToInt() == ParticleSpecs.SHAPE_STICKER)
                    if (!picture) {
                        val colorKey = ParticleStack.colorKey(l.id)
                        com.subspace.stickerlab.ui.common.SegmentedBar(listOf("Particle's color", "Own color"), if (l.ownColor) 1 else 0, Modifier.fillMaxWidth().padding(vertical = 2.dp)) { i ->
                            vm.editSel { e ->
                                // starts with the particle's first color, so that the hue slider has one to turn
                                val c = e.particleColors[colorKey] ?: e.particleColor("a")
                                ParticleStack.update(e.copy(particleColors = if (i == 1) e.particleColors + (colorKey to c) else e.particleColors), l.id) { it.copy(ownColor = i == 1) }
                            }
                        }
                        if (l.ownColor) HueRow(
                            "Color", el.particleColor(colorKey), { v -> vm.editSel(live = true) { it.copy(particleColors = it.particleColors + (colorKey to v)) } }, vm::commit,
                            onCustom = { onColor(name(el, l), Props.particleColor(el.id, colorKey), PATTERN_COLORS) },
                        )
                    }
                }
            }
        }
    }
}

/** Half the width of the finished particle's picture, in its radii. */
private const val VIEW = 1.6f

private fun anim(el: Element, l: ParticleLayer) = if (l.id.isEmpty()) el.particle("anim").roundToInt() else l.anim

private fun name(el: Element, l: ParticleLayer): String = anim(el, l).let { a ->
    if (a > 0) AnimSheets.defs.getOrNull(a - 1)?.name else ParticleSpecs.SHAPES.getOrNull(if (l.id.isEmpty()) el.particle("shape").roundToInt() else l.shape)
} ?: "?"

/** Puts another shape in front, a bit smaller so that the one behind still shows, and opens the shape menu for it. */
@Composable
internal fun AddShapeButton(vm: EditorViewModel, count: Int, onAdded: (String) -> Unit = {}) {
    val green = Color(0xFF3DBB6A)
    if (count < ParticleStack.MOST) Row(
        Modifier.clip(RoundedCornerShape(9.dp)).background(green.copy(alpha = 0.16f)).clickable {
            val id = Ids.new("ly")
            // in the opposite color, so that it shows on the ones under it
            vm.editSel { e ->
                val hsv = FloatArray(3); android.graphics.Color.colorToHSV(e.particleColor("a"), hsv)
                val other = android.graphics.Color.HSVToColor(floatArrayOf((hsv[0] + 180f) % 360f, maxOf(hsv[1], 0.6f), maxOf(hsv[2], 0.9f)))
                ParticleStack.add(e.copy(particleColors = e.particleColors + (ParticleStack.colorKey(id) to other)), ParticleLayer(id = id, size = 0.6f, ownColor = true))
            }
            onAdded(id); vm.openShapeMenu(0, id)
        }.padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(Icons.Filled.Add, null, Modifier.size(18.dp), tint = green)
        Text("Add a shape", fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Small(icon: ImageVector, says: String, onClick: () -> Unit) = Box(
    Modifier.size(width = 28.dp, height = 40.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center,
) { Icon(icon, says, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
