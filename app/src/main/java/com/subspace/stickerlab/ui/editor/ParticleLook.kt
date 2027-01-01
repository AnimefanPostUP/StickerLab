package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.propTap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.ParticleColors
import com.subspace.stickerlab.anim.ParticleDrawer
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.Gradients
import com.subspace.stickerlab.data.PARTICLE_BLENDS
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.Variables
import com.subspace.stickerlab.data.particleBlendIndex
import kotlin.math.roundToInt

private fun composeBlend(m: android.graphics.BlendMode?): BlendMode = when (m) {
    android.graphics.BlendMode.PLUS -> BlendMode.Plus
    android.graphics.BlendMode.SCREEN -> BlendMode.Screen
    android.graphics.BlendMode.MULTIPLY -> BlendMode.Multiply
    android.graphics.BlendMode.OVERLAY -> BlendMode.Overlay
    android.graphics.BlendMode.LIGHTEN -> BlendMode.Lighten
    android.graphics.BlendMode.DARKEN -> BlendMode.Darken
    android.graphics.BlendMode.DIFFERENCE -> BlendMode.Difference
    else -> BlendMode.SrcOver
}

/** Three colors the particles of [el] have; all alike, two are drawn darker so that it shows where they overlap. */
internal fun blendColors(el: Element, doc: AnimDoc): List<Color> {
    val keys = ParticleSpecs.colors.map { it.key }
    val a = Color(el.particleColor(keys[0])); val b = Color(el.particleColor(keys.getOrElse(1) { keys[0] }))
    val mode = el.particle("colorMode").roundToInt()
    val grad = if (mode == ParticleSpecs.COLOR_GRADIENT_LIFE || mode == ParticleSpecs.COLOR_GRADIENT_RANDOM) Variables.gradient(doc, el.particleGradient) else null
    val got = when {
        grad != null -> listOf(0f, 0.5f, 1f).map { Color(Gradients.colorAt(grad, it)) }
        mode == 0 -> listOf(a, a, a)
        mode == 3 || mode == 4 -> listOf(0f, 120f, 240f).map { Color.hsv(it, 0.8f, 1f) }
        else -> listOf(a, lerp(a, b, 0.5f), b)
    }.map { it.copy(alpha = 1f) }
    fun far(x: Color, y: Color) = maxOf(kotlin.math.abs(x.red - y.red), kotlin.math.abs(x.green - y.green), kotlin.math.abs(x.blue - y.blue))
    if (far(got[0], got[1]) > 0.12f || far(got[1], got[2]) > 0.12f) return got
    return listOf(1f, 0.75f, 0.5f).mapIndexed { i, k -> got[i].let { Color(it.red * k, it.green * k, it.blue * k) } }
}

/** One system's particle as the menus show it: its shapes put together, in a color. */
internal class ParticlePictures(private val el: Element, private val sprite: android.graphics.Bitmap?) {
    private val drawer = ParticleDrawer(1f)
    /** [kind]: which of its different particles. */
    fun of(color: Color, px: Int = 48, el: Element = this.el, kind: String = ""): ImageBitmap = drawer.picture(el, color.toArgb(), px, sprite, kind).asImageBitmap()
}

@Composable
internal fun particlePictures(el: Element, doc: AnimDoc, imageThumbs: Map<String, ImageBitmap>): ParticlePictures {
    val thumb = if (el.particle("shape").roundToInt() == ParticleSpecs.SHAPE_IMAGE) doc.element(el.particleSprite)?.let { imageThumbs[it.image] } else null
    return remember(el.particles, el.particleColors, el.particleLayers, thumb) {
        ParticlePictures(el, thumb?.asAndroidBitmap()?.let { if (it.config == android.graphics.Bitmap.Config.HARDWARE) it.copy(android.graphics.Bitmap.Config.ARGB_8888, false) else it })
    }
}

/** [picture] in the middle of the box, as large as it fits with [room] around. */
internal fun DrawScope.fitPicture(picture: ImageBitmap, share: Float = 0.86f, dx: Float = 0f, dy: Float = 0f, blend: BlendMode = BlendMode.SrcOver, alpha: Float = 1f) {
    val g = size.minDimension * share
    val fit = g / maxOf(picture.width, picture.height); val pw = picture.width * fit; val ph = picture.height * fit
    drawImage(
        picture, dstOffset = IntOffset((size.width / 2 + dx * g - pw / 2).roundToInt(), (size.height / 2 + dy * g - ph / 2).roundToInt()),
        dstSize = IntSize(pw.roundToInt().coerceAtLeast(1), ph.roundToInt().coerceAtLeast(1)), blendMode = blend, alpha = alpha,
    )
}

/** Three particles ([pics]) over each other in [mode]. */
private fun DrawScope.overlapping(pics: List<ImageBitmap>, mode: BlendMode) {
    // on a layer of their own: they blend with each other, not with what is behind
    drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint())
    listOf(-0.24f to 0.14f, 0.24f to 0.14f, 0f to -0.14f).forEachIndexed { k, (x, y) -> fitPicture(pics[k], 0.74f, x, y, mode) }
    drawContext.canvas.restore()
}

/** A choice as a row: its name (tap: its small menu, held: its property panel), and what is picked with its picture, which opens the menu ([menu]) of them. */
@Composable
private fun MenuRow(label: String, path: String, picked: String, onOpen: () -> Unit, draw: DrawScope.() -> Unit, menu: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val host = com.subspace.stickerlab.ui.common.LocalPropHost.current
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label, Modifier.weight(1f).padding(start = 4.dp, end = 8.dp).clip(RoundedCornerShape(6.dp)).propTap(path),
            fontSize = 12.sp, lineHeight = 14.sp,
        )
        Box {
            Row(
                Modifier.width(210.dp).height(40.dp).clip(RoundedCornerShape(8.dp)).background(scheme.primary.copy(alpha = 0.14f))
                    .clickable(onClickLabel = label, onClick = onOpen).padding(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Canvas(Modifier.width(72.dp).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(BEHIND), draw)
                Text(picked, Modifier.weight(1f).padding(horizontal = 6.dp), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.primary)
                Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(20.dp), tint = scheme.primary)
            }
            menu()
        }
    }
}

/** How the particles blend over each other, picked as in the effects' blend menu: a picture per mode of three particles of this system. */
@Composable
internal fun ParticleBlendPicker(el: Element, doc: AnimDoc, label: String, path: String, imageThumbs: Map<String, ImageBitmap>, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val cur = particleBlendIndex(el)
    val made = particlePictures(el, doc, imageThumbs)
    val pics = remember(made, el.particleGradient, doc.globals) { com.subspace.stickerlab.data.ParticleStack.kinds(el).let { k -> blendColors(el, doc).mapIndexed { i, c -> made.of(c, kind = k[i % k.size]) } } }
    val names = PARTICLE_BLENDS.map { it.first.substringBefore(" (") }
    MenuRow(label, path, names[cur], { open = !open }, { overlapping(pics, composeBlend(PARTICLE_BLENDS[cur].second)) }) {
        val previews = if (!open) null else remember(pics) {
            PARTICLE_BLENDS.indices.associateWith { i -> painter { overlapping(pics, composeBlend(PARTICLE_BLENDS[i].second)) } }
        }
        com.subspace.stickerlab.ui.common.BlendMenu(open, { open = false }, names, cur, label, previews = previews, showPreviews = true, onPick = onPick)
    }
}

/** Where the particles are born, picked by pictures: the emitter's shape with particles on it. */
@Composable
internal fun EmitterPicker(el: Element, label: String, path: String, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val cur = el.particle("emitter").roundToInt().coerceIn(ParticleSpecs.EMITTERS.indices)
    MenuRow(label, path, ParticleSpecs.EMITTERS[cur], { open = !open }, { emitterPicture(cur) }) {
        com.subspace.stickerlab.ui.common.PictureMenu(open, { open = false }, ParticleSpecs.EMITTERS, cur, label, columns = 3, draw = { emitterPicture(it) }, onPick = onPick)
    }
}

private fun DrawScope.emitterPicture(kind: Int) {
    val line = Color(0xFFFF9100); val dot = Color(0xFFFFE0A3)
    val c = Offset(size.width / 2, size.height / 2); val h = size.height * 0.34f; val w = minOf(size.width * 0.36f, h * 1.7f)
    val pen = androidx.compose.ui.graphics.drawscope.Stroke(1.4.dp.toPx())
    val r = size.height * 0.045f
    fun u(i: Int, j: Int) = kotlin.math.abs(kotlin.math.sin(i * 12.9898 + j * 78.233) * 43758.5453).let { (it - kotlin.math.floor(it)).toFloat() }
    fun at(a: Float, far: Float) = c + Offset(kotlin.math.cos(a) * w * far, kotlin.math.sin(a) * h * far)
    val turn = 2f * Math.PI.toFloat()
    when (kind) {
        // (a point: they come out of it all ways)
        0 -> { for (i in 0 until 14) { val a = i / 14f * turn; val f = 0.35f + 0.65f * u(i, 1); drawCircle(dot.copy(alpha = 1.1f - f), r, c + Offset(kotlin.math.cos(a), kotlin.math.sin(a)) * (h * f)) }; drawCircle(line, r * 1.9f, c) }
        1 -> { drawLine(line, c - Offset(w, 0f), c + Offset(w, 0f), pen.width); for (i in 0 until 9) drawCircle(dot, r, c + Offset(w * (i / 4f - 1f), 0f)) }
        2 -> { drawOval(line, c - Offset(w, h), Size(2 * w, 2 * h), style = pen); for (i in 0 until 22) drawCircle(dot, r, at(u(i, 1) * turn, kotlin.math.sqrt(u(i, 2)) * 0.92f)) }
        3 -> { drawRect(line, c - Offset(w, h), Size(2 * w, 2 * h), style = pen); for (i in 0 until 22) drawCircle(dot, r, c + Offset(w * 0.92f * (2 * u(i, 3) - 1f), h * 0.9f * (2 * u(i, 4) - 1f))) }
        4 -> { drawOval(line, c - Offset(w, h), Size(2 * w, 2 * h), style = pen); for (i in 0 until 14) drawCircle(dot, r, at(i / 14f * turn, 1f)) }
        ParticleSpecs.EMITTER_SHAPE, ParticleSpecs.EMITTER_PICTURE -> {
            // (a star; a picture: hills in a frame, the particles in their own colors)
            val star = kind == ParticleSpecs.EMITTER_SHAPE
            val k = h * 1.15f
            val shape = androidx.compose.ui.graphics.Path().apply {
                if (star) for (i in 0 until 10) { val a = (i / 10f - 0.25f) * turn; val f = if (i % 2 == 0) k else k * 0.45f; (c + Offset(kotlin.math.cos(a), kotlin.math.sin(a)) * f).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
                else { moveTo(c.x - w, c.y + h); lineTo(c.x - w * 0.35f, c.y - h * 0.45f); lineTo(c.x + w * 0.1f, c.y + h * 0.3f); lineTo(c.x + w * 0.45f, c.y - h * 0.1f); lineTo(c.x + w, c.y + h) }
                close()
            }
            if (!star) drawRect(line, c - Offset(w, h), Size(2 * w, 2 * h), style = pen)
            drawPath(shape, line.copy(alpha = 0.25f)); drawPath(shape, line, style = pen)
            val m = android.graphics.Region().apply { setPath(android.graphics.Path(shape.asAndroidPath()), android.graphics.Region(0, 0, size.width.toInt() + 1, size.height.toInt() + 1)) }
            for (i in 0 until 90) { val p = c + Offset(w * (2 * u(i, 7) - 1f), k * (2 * u(i, 8) - 1f)); if (m.contains(p.x.toInt(), p.y.toInt())) drawCircle(if (star || i % 2 == 0) dot else Color(0xFF7FD1AE), r, p) }
        }
        else -> { val p = 1.5.dp.toPx(); drawRect(line, Offset(p, p), Size(size.width - 2 * p, size.height - 2 * p), style = pen); for (i in 0 until 30) drawCircle(dot, r, Offset(size.width * (0.05f + 0.9f * u(i, 5)), size.height * (0.1f + 0.8f * u(i, 6)))) }
    }
}

/** A picture for a menu's tile, painted by [draw]. */
internal fun painter(draw: DrawScope.() -> Unit): Painter = object : Painter() {
    override val intrinsicSize = Size(160f, 160f)
    override fun DrawScope.onDraw() = draw()
}

internal val BEHIND = Color(0xFF2E2E38)

/** The random numbers of the particles shown in [ParticleColorPicker] (color, hue shift): spread out, as many particles would be. */
private val SAMPLES = listOf(0.1f to 0.65f, 0.62f to 0.15f, 0.36f to 0.9f, 0.88f to 0.4f)

/** How particles are colored: per way, four particles below each other, each from its birth (left) to its end (right). */
@Composable
internal fun ParticleColorPicker(el: Element, doc: AnimDoc, label: String, path: String, onPick: (Int) -> Unit) {
    val cur = el.particle("colorMode").roundToInt()
    val modes = ParticleSpecs.COLOR_MODES
    val rows = remember(el.particles, el.particleColors, el.particleDist, el.particleGradient, doc.globals) {
        val grad = Variables.gradient(doc, el.particleGradient)
        modes.indices.map { m -> ParticleColors(el, grad, m).let { c -> SAMPLES.map { (u, h) -> List(13) { Color(c.at(it / 12f, u, h)) } } } }
    }
    var open by remember { mutableStateOf(false) }
    val lines: DrawScope.(Int) -> Unit = { m ->
        val pad = size.height * 0.11f; val gap = size.height * 0.055f
        val high = (size.height - 2 * pad - 3 * gap) / 4
        rows[m].forEachIndexed { k, colors ->
            drawRoundRect(
                Brush.horizontalGradient(colors, pad, size.width - pad), Offset(pad, pad + k * (high + gap)),
                Size(size.width - 2 * pad, high), CornerRadius(high / 2),
            )
        }
    }
    MenuRow(label, path, modes.getOrElse(cur) { "" }, { open = !open }, { lines(cur.coerceIn(modes.indices)) }) {
        com.subspace.stickerlab.ui.common.PictureMenu(
            open, { open = false }, modes, cur, "Color of the particles", note = "Each line is a particle: birth on the left, end on the right.", draw = lines, onPick = onPick,
        )
    }
}

/** How trails are colored: per way, four trails below each other from the particle (left) to the trail's end, of younger (top) to older (bottom) particles. */
@Composable
internal fun TrailColorPicker(el: Element, doc: AnimDoc, label: String, path: String, onPick: (Int) -> Unit) {
    val modes = ParticleSpecs.TRAIL_COLORS
    val cur = el.particle("trailColor").roundToInt().coerceIn(modes.indices)
    val rows = remember(el.particles, el.particleColors, el.particleDist, el.particleGradient, el.trailGradient, doc.globals) {
        val heads = ParticleColors(el, Variables.gradient(doc, el.particleGradient))
        val grad = Variables.gradient(doc, el.trailGradient)
        modes.indices.map { m ->
            val c = com.subspace.stickerlab.anim.TrailColors(el, grad, m)
            SAMPLES.mapIndexed { k, (u, h) -> ((k + 0.5f) / SAMPLES.size).let { age -> heads.at(age, u, h).let { p -> Color(p) to List(9) { Color(c.at(it / 8f, p, age, u)) } } } }
        }
    }
    var open by remember { mutableStateOf(false) }
    val draw: DrawScope.(Int) -> Unit = { m ->
        val pad = size.height * 0.1f; val high = (size.height - 2 * pad) / SAMPLES.size
        rows[m].forEachIndexed { k, (head, colors) ->
            val y = pad + (k + 0.5f) * high; val r = high * 0.4f; val x = pad + r; val end = size.width - pad
            val ribbon = androidx.compose.ui.graphics.Path().apply { moveTo(x, y - r * 0.8f); lineTo(end, y - r * 0.12f); lineTo(end, y + r * 0.12f); lineTo(x, y + r * 0.8f); close() }
            drawPath(ribbon, Brush.horizontalGradient(colors, x, end))
            drawCircle(head, r, Offset(x, y))
        }
    }
    MenuRow(label, path, modes[cur], { open = !open }, { draw(cur) }) {
        com.subspace.stickerlab.ui.common.PictureMenu(
            open, { open = false }, modes, cur, "Color of the trails", note = "Each line is a particle with its trail: young ones on top, old ones at the bottom.", draw = draw, onPick = onPick,
        )
    }
}

/** How the trails blend over each other and what is behind them, by pictures of three crossing ones; first: as the particles do. */
@Composable
internal fun TrailBlendPicker(el: Element, doc: AnimDoc, label: String, path: String, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val names = listOf("As the particles") + PARTICLE_BLENDS.map { it.first.substringBefore(" (") }
    val cur = el.particle("trailBlend").roundToInt().coerceIn(names.indices)
    val heads = remember(el.particles, el.particleColors, el.particleGradient, doc.globals) { blendColors(el, doc) }
    val colors = remember(heads, el.trailGradient) {
        val c = com.subspace.stickerlab.anim.TrailColors(el, Variables.gradient(doc, el.trailGradient))
        heads.mapIndexed { k, h -> List(7) { Color(c.at(it / 6f, h.toArgb(), (k + 0.5f) / 3f, SAMPLES[k].first)).copy(alpha = 1f) } }
    }
    fun mode(i: Int) = composeBlend(PARTICLE_BLENDS[if (i == 0) particleBlendIndex(el) else i - 1].second)
    val draw: DrawScope.(Int) -> Unit = { i ->
        drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint())
        val c = Offset(size.width / 2, size.height / 2); val l = size.minDimension * 0.46f; val wide = size.minDimension * 0.2f
        colors.forEachIndexed { k, cs ->
            val a = Math.toRadians(20.0 + 60.0 * k); val v = Offset(kotlin.math.cos(a).toFloat(), kotlin.math.sin(a).toFloat()) * l
            drawLine(Brush.linearGradient(cs, c - v, c + v), c - v, c + v, wide, blendMode = mode(i))
        }
        drawContext.canvas.restore()
    }
    MenuRow(label, path, names[cur], { open = !open }, { draw(cur) }) {
        val previews = if (!open) null else remember(colors) { names.indices.associateWith { i -> painter { draw(i) } } }
        com.subspace.stickerlab.ui.common.BlendMenu(open, { open = false }, names, cur, label, previews = previews, showPreviews = true, onPick = onPick)
    }
}
