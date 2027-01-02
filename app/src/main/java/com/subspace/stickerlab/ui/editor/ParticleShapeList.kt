package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.subspace.stickerlab.ui.common.Touch
import com.subspace.stickerlab.ui.common.dragOn
import com.subspace.stickerlab.ui.common.restFirst
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.HueRow
import com.subspace.stickerlab.ui.common.LabTracks
import com.subspace.stickerlab.ui.common.Tracks
import kotlin.math.roundToInt

/**
 * The different particles of a system in rows, each with its part of all of them, under a bar to add, copy and delete;
 * then the picked one: a large picture on which its picked shape is dragged into place with that shape's settings beside it,
 * how many of all particles it is, and in a box that scrolls on its own the shapes it is put together from (the top one is in
 * front), each with its blend mode, dragged by the grip into another order.
 */
@Composable
internal fun ParticleShapeList(el: Element, doc: AnimDoc, vm: EditorViewModel, imageThumbs: Map<String, ImageBitmap>, onColor: ColorOpener) {
    val scheme = MaterialTheme.colorScheme
    val kinds = ParticleStack.kinds(el)
    val kind = vm.particleKind.takeIf { it.first == el.id && it.second in kinds }?.second ?: kinds.first()
    val made = particlePictures(el, doc, imageThumbs)
    val color = remember(made) { blendColors(el, doc).first() }
    KindGrid(el, vm, kinds, kind, made, color)
    val layers = ParticleStack.ofKind(el, kind)
    var picked by remember(el.id, kind) { mutableStateOf<String?>(null) }
    val sel = layers.firstOrNull { it.id == picked } ?: layers.last()
    val now by rememberUpdatedState(sel)
    val nowKind by rememberUpdatedState(kind)
    // the finished particle: 1.6 radii to each side
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
    // (narrow, beside the mini hierarchy: the settings keep the larger half)
    val side = minOf(172.dp, maxWidth * 0.45f)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val whole = remember(made, kind) { made.of(color, 128, kind = kind) }
        Canvas(
            Modifier.size(side).clip(RoundedCornerShape(12.dp)).background(BEHIND).semantics { contentDescription = "Picked particle" }.pointerInput(el.id) {
                // (a finger that scrolls the menu leaves the shape where it is)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (restFirst(down) != Touch.DRAG) return@awaitEachGesture
                    val id = now.id; val from = Offset(now.x, now.y); val per = size.width / (2 * VIEW)
                    fun put(p: Offset) = vm.editSel(live = true) { e -> ParticleStack.update(e, id) { it.copy(x = p.x.coerceIn(-1.5f, 1.5f), y = p.y.coerceIn(-1.5f, 1.5f)) } }
                    if (dragOn(down) { put(from + (it - down.position) / per) }) put(from)
                    vm.commit()
                }
            },
        ) {
            val r = size.width / (2 * VIEW)
            val k = r / 128f
            fitPicture(whole, share = maxOf(whole.width, whole.height) * k / size.width)
            // where the picked one is
            if (layers.size > 1) drawCircle(Color.White.copy(alpha = 0.55f), r * sel.size, Offset(size.width / 2 + sel.x * r, size.height / 2 + sel.y * r), style = Stroke(1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
        }
        Column(Modifier.weight(1f)) { ShapeSettings(el, vm, sel, onColor) }
    }
    }
    if (kinds.size > 1) {
        val at = kinds.indexOf(kind)
        val part = ParticleStack.shares(el)[at]
        val counts = remember(el.particles, el.particleLayers) { ParticleStack.counts(el) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                CompactSlider("Share", ParticleStack.share(el, kind), 0f..100f, 100f, { v -> vm.editSel(live = true) { ParticleStack.setShare(it, kind, v) } }, vm::commit, "%.0f%%", track = Tracks.Width)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("= ${percent(part)}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = scheme.primary, maxLines = 1)
                Text("${counts[at]} of ${counts.sum()}", fontSize = 10.sp, color = scheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
    val heights = remember { HashMap<String, Int>() }
    var dragged by remember { mutableStateOf<String?>(null) }
    var off by remember { mutableFloatStateOf(0f) }
    val order by rememberUpdatedState(layers.map { it.id })
    ListBar(if (layers.size == 1) "1 shape" else "${layers.size} shapes, front to back") {
        if (layers.size < ParticleStack.MOST) {
            Small(Icons.Filled.Add, "Add a shape", GREEN) { picked = addShape(vm, kind) }
            Small(Icons.Filled.ContentCopy, "Copy this shape") {
                val to = Ids.new("ly")
                vm.editSel { ParticleStack.copy(it, sel.id, to) }; picked = to
            }
        }
        if (layers.size > 1) Small(Icons.Filled.Delete, "Delete this shape") { vm.editSel { ParticleStack.remove(it, sel.id) }; picked = null }
    }
    Column(
        Modifier.fillMaxWidth().heightIn(max = 210.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, scheme.outlineVariant, RoundedCornerShape(10.dp))
            .verticalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
    layers.reversed().forEach { l ->
        key(l.id) {
            val on = l.id == sel.id
            Column(
                Modifier.zIndex(if (dragged == l.id) 1f else 0f).graphicsLayer { if (dragged == l.id) { translationY = off; shadowElevation = 12f } }
                    .onSizeChanged { heights[l.id] = it.height }.padding(vertical = 2.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (on) scheme.secondaryContainer else scheme.surfaceContainerHighest)
                    .border(1.dp, if (on) scheme.primary else scheme.outlineVariant, RoundedCornerShape(10.dp)).padding(horizontal = 4.dp),
            ) {
                Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        Modifier.size(width = 26.dp, height = 44.dp).pointerInput(l.id) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (restFirst(down) != Touch.DRAG) return@awaitEachGesture
                                dragged = l.id; off = 0f
                                drag(down.id) { c ->
                                    off += c.position.y - c.previousPosition.y; c.consume()
                                    // over the middle of the next one: they change places (up the list = further in front)
                                    val at = order.indexOf(l.id); val up = off < 0f
                                    val h = order.getOrNull(if (up) at + 1 else at - 1)?.let { heights[it] }
                                    if (h != null && kotlin.math.abs(off) > h / 2f) {
                                        vm.editSel(live = true) { ParticleStack.move(it, at, if (up) at + 1 else at - 1, nowKind) }
                                        off += if (up) h else -h
                                    }
                                }
                                dragged = null; vm.commit()
                            }
                        },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.DragIndicator, "Drag ${name(el, l)}", Modifier.size(20.dp), tint = scheme.onSurfaceVariant) }
                    val pic = remember(made, l) {
                        // alone and upright in the middle, in its own color
                        val only = l.copy(on = true, x = 0f, y = 0f, size = 1f, opacity = 1f, blend = 0, kind = "")
                        made.of(color, 32, el.copy(particleLayers = if (l.id.isEmpty()) listOf(only) else listOf(ParticleLayer(on = false), only)))
                    }
                    Canvas(Modifier.size(38.dp).clip(RoundedCornerShape(7.dp)).background(BEHIND).clickable(onClickLabel = "Change this shape") { picked = l.id; vm.openShapeMenu(if (anim(el, l) > 0) 2 else 0, l.id) }) {
                        fitPicture(pic, alpha = if (l.on) 1f else 0.35f)
                    }
                    Row(Modifier.weight(1f).height(44.dp).clickable { picked = l.id }, verticalAlignment = Alignment.CenterVertically) {
                        Text(name(el, l), Modifier.weight(1f), fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    // (the one at the back has nothing under it)
                    if (l.id != layers.first().id) Box {
                        var open by remember { mutableStateOf(false) }
                        com.subspace.stickerlab.ui.common.BlendButton(ParticleStack.BLENDS.getOrElse(l.blend) { ParticleStack.BLENDS[0] }.first, scheme.primary, "Blend of ${name(el, l)}") { open = !open }
                        val previews = if (!open) null else remember(made, l) {
                            ParticleStack.BLENDS.indices.associateWith { i ->
                                val p = made.of(color, 32, ParticleStack.update(el, l.id) { it.copy(blend = i, on = true) }, kind)
                                painter { fitPicture(p) }
                            }
                        }
                        com.subspace.stickerlab.ui.common.BlendMenu(
                            open, { open = false }, ParticleStack.BLENDS.map { it.first }, l.blend, "Blend over the shapes under it", previews = previews, showPreviews = true,
                        ) { i -> vm.editSel { ParticleStack.update(it, l.id) { x -> x.copy(blend = i) } } }
                    }
                    if (layers.size > 1) Small(if (l.on) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, if (l.on) "Hide ${name(el, l)}" else "Show ${name(el, l)}") {
                        vm.editSel { ParticleStack.update(it, l.id) { x -> x.copy(on = !x.on) } }
                    }
                }
            }
        }
    }
    }
}

/** The settings of shape [l]: its size, how it lies, where, and its color. */
@Composable
private fun ShapeSettings(el: Element, vm: EditorViewModel, l: ParticleLayer, onColor: ColorOpener) {
    @Composable
    fun slide(label: String, v: Float, range: ClosedFloatingPointRange<Float>, default: Float, format: String, track: com.subspace.stickerlab.ui.common.SliderTrack, f: (ParticleLayer, Float) -> ParticleLayer) =
        CompactSlider(label, v, range, default, { n -> vm.editSel(live = true) { ParticleStack.update(it, l.id) { x -> f(x, n) } } }, vm::commit, format, track = track)
    slide("Size", l.size, 0.05f..2f, 1f, "×%.2f", Tracks.Width) { x, n -> x.copy(size = n) }
    slide("Position X", l.x, -1.5f..1.5f, 0f, "%.2f", Tracks.Plain) { x, n -> x.copy(x = n) }
    slide("Position Y", l.y, -1.5f..1.5f, 0f, "%.2f", Tracks.Plain) { x, n -> x.copy(y = n) }
    slide("Rotation", l.turn, -180f..180f, 0f, "%.0f°", LabTracks.Angle) { x, n -> x.copy(turn = n) }
    slide("Opacity", l.opacity, 0f..1f, 1f, "%.2f", Tracks.Overlay) { x, n -> x.copy(opacity = n) }
    // (a picture keeps its own colors)
    if (anim(el, l) > 0 || (l.id.isEmpty() && el.particle("shape").roundToInt() == ParticleSpecs.SHAPE_IMAGE)) return
    val colorKey = ParticleStack.colorKey(l.id)
    com.subspace.stickerlab.ui.common.SegmentedBar(listOf("System color", "Own"), if (l.ownColor) 1 else 0, Modifier.fillMaxWidth()) { i ->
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

/** The bar over a list: what it holds and the buttons for it. */
@Composable
private fun ListBar(title: String, buttons: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) = Row(
    Modifier.fillMaxWidth().padding(top = 2.dp).height(34.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
) {
    Text(title, Modifier.weight(1f).padding(start = 4.dp), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    buttons()
}

private val GREEN = Color(0xFF3DBB6A)

/** A part of all as percent: whole numbers, small ones finer. */
private fun percent(v: Float) = if (v > 0f && v < 0.0995f) "%.1f%%".format(v * 100) else "%.0f%%".format(v * 100)

/** The particles of a system as pictures with their part of all, as many in a row as set; the bar over them adds, copies and deletes. */
@Composable
private fun KindGrid(el: Element, vm: EditorViewModel, kinds: List<String>, kind: String, made: ParticlePictures, color: Color) {
    val scheme = MaterialTheme.colorScheme
    val shares = ParticleStack.shares(el)
    val columns = vm.appPrefs.settings.collectAsState().value.particleColumns.coerceIn(KIND_COLUMNS)
    com.subspace.stickerlab.ui.common.MenuHead { ListBar(if (kinds.size == 1) "1 particle" else "${kinds.size} particles") {
        if (kinds.size < ParticleStack.MOST_KINDS) {
            Small(Icons.Filled.Add, "Add a particle", GREEN) {
                val to = Ids.new("pk"); val id = Ids.new("ly")
                // (not the shape there already)
                val shape = if (el.particle("shape").roundToInt() == 2) 0 else 2
                vm.editSel { ParticleStack.addKind(it, ParticleLayer(id = id, shape = shape, kind = to)) }
                vm.particleKind = el.id to to; vm.openShapeMenu(0, id)
            }
            Small(Icons.Filled.ContentCopy, "Copy this particle") {
                val to = Ids.new("pk")
                vm.editSel { ParticleStack.copyKind(it, kind, to) { Ids.new("ly") } }
                vm.particleKind = el.id to to
            }
        }
        if (kinds.size > 1) Small(Icons.Filled.Delete, "Delete this particle") { vm.editSel { ParticleStack.removeKind(it, kind) }; vm.particleKind = el.id to "" }
        ColumnsButton(columns, range = KIND_COLUMNS) { n -> vm.appPrefs.update { it.copy(particleColumns = n) } }
    } }
    val corner = RoundedCornerShape(if (columns > 5) 7.dp else 10.dp)
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (row in kinds.withIndex().chunked(columns)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for ((i, k) in row) key(k) {
                Box(
                    Modifier.weight(1f).aspectRatio(1f).clip(corner).background(BEHIND)
                        .border(if (k == kind) 2.dp else 1.dp, if (k == kind) scheme.primary else scheme.outlineVariant, corner)
                        .clickable(onClickLabel = "Particle ${i + 1}") { vm.particleKind = el.id to k },
                ) {
                    val pic = remember(made, k) { made.of(color, 48, kind = k) }
                    Canvas(Modifier.fillMaxSize().padding(if (columns > 5) 4.dp else 8.dp).semantics { contentDescription = "Particle ${i + 1}" }) { fitPicture(pic, alpha = if (shares[i] > 0f) 1f else 0.35f) }
                    if (kinds.size > 1) Text(
                        percent(shares[i]), fontSize = if (columns > 5) 8.sp else 10.sp, lineHeight = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, softWrap = false,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp).clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 3.dp),
                    )
                }
            }
            repeat(columns - row.size) { Box(Modifier.weight(1f)) }
        }
    }
}

/** How many particles can be in a row. */
private val KIND_COLUMNS = 4..10

/** Half the width of the finished particle's picture, in its radii. */
private const val VIEW = 1.6f

private fun anim(el: Element, l: ParticleLayer) = if (l.id.isEmpty()) el.particle("anim").roundToInt() else l.anim

private fun name(el: Element, l: ParticleLayer): String = anim(el, l).let { a ->
    if (a > 0) AnimSheets.defs.getOrNull(a - 1)?.name else ParticleSpecs.SHAPES.getOrNull(if (l.id.isEmpty()) el.particle("shape").roundToInt() else l.shape)
} ?: "?"

/** Puts another shape in front, a bit smaller so that the one behind still shows, and opens the shape menu for it. Its name. */
private fun addShape(vm: EditorViewModel, kind: String): String {
    val id = Ids.new("ly")
    // in the opposite color, so that it shows on the ones under it
    vm.editSel { e ->
        val hsv = FloatArray(3); android.graphics.Color.colorToHSV(e.particleColor("a"), hsv)
        val other = android.graphics.Color.HSVToColor(floatArrayOf((hsv[0] + 180f) % 360f, maxOf(hsv[1], 0.6f), maxOf(hsv[2], 0.9f)))
        ParticleStack.add(e.copy(particleColors = e.particleColors + (ParticleStack.colorKey(id) to other)), ParticleLayer(id = id, size = 0.6f, ownColor = true, kind = kind))
    }
    vm.openShapeMenu(0, id)
    return id
}

@Composable
private fun Small(icon: ImageVector, says: String, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant, onClick: () -> Unit) = Box(
    Modifier.size(width = 32.dp, height = 34.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center,
) { Icon(icon, says, Modifier.size(if (tint == GREEN) 22.dp else 17.dp), tint = tint) }
