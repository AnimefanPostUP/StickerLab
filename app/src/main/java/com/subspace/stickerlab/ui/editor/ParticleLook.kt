package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.AnimSheets
import com.subspace.stickerlab.anim.ParticleColors
import com.subspace.stickerlab.anim.SpriteSheets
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

/** How the particles blend over each other: a picture per way, of three particles in the system's shape and colors. */
@Composable
internal fun ParticleBlendPicker(el: Element, doc: AnimDoc, label: String, path: String, imageThumbs: Map<String, ImageBitmap>, onPick: (Int) -> Unit) {
    val cur = particleBlendIndex(el)
    val (picture, own) = particlePicture(el, doc, imageThumbs)
    val colors = remember(el.particles, el.particleColors, el.particleGradient, doc.inputs) { blendColors(el, doc) }
    ChoiceTitle(label, path)
    PARTICLE_BLENDS.indices.chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            row.forEach { i ->
                PictureChoice(PARTICLE_BLENDS[i].first, i == cur, 58.dp, Modifier.weight(1f), { onPick(i) }) {
                        val mode = composeBlend(PARTICLE_BLENDS[i].second)
                        val g = size.height * 0.74f
                        val fit = g / maxOf(picture.width, picture.height); val pw = picture.width * fit; val ph = picture.height * fit
                        // on a layer of their own: they blend with each other, not with what is behind
                        drawContext.canvas.saveLayer(Rect(androidx.compose.ui.geometry.Offset.Zero, size), Paint())
                        listOf(-0.24f to 0.14f, 0.24f to 0.14f, 0f to -0.14f).forEachIndexed { k, (x, y) ->
                            drawImage(
                                picture, dstOffset = IntOffset((size.width / 2 + x * g - pw / 2).roundToInt(), (size.height / 2 + y * g - ph / 2).roundToInt()),
                                dstSize = IntSize(pw.roundToInt().coerceAtLeast(1), ph.roundToInt().coerceAtLeast(1)),
                                colorFilter = if (own) null else ColorFilter.tint(colors[k]), blendMode = mode,
                            )
                        }
                        drawContext.canvas.restore()
                }
            }
        }
    }
}

/** What a particle of [el] looks like: its shape in white (it gets the particle's color), or a sticker's / an animation's picture as it is (true). */
@Composable
internal fun particlePicture(el: Element, doc: AnimDoc, imageThumbs: Map<String, ImageBitmap>): Pair<ImageBitmap, Boolean> {
    val anim = el.particle("anim").roundToInt().coerceIn(0, AnimSheets.defs.size)
    if (anim > 0) return animPicture(anim) to true
    val shape = el.particle("shape").roundToInt()
    if (shape != ParticleSpecs.SHAPE_STICKER) return shapeImage(shape.coerceIn(ParticleSpecs.SHAPES.indices)) to false
    return doc.element(el.particleSprite)?.let { imageThumbs[it.image] }?.let { it to true } ?: (shapeImage(0) to false)
}

/** A frame of ready-made animation [anim] (from 1). */
@Composable
private fun animPicture(anim: Int): ImageBitmap = remember(anim) {
    val b = AnimSheets.bitmap(anim - 1); val r = SpriteSheets.cell(AnimSheets.SHEET, b.width, b.height, AnimSheets.SHEET.count / 3)
    android.graphics.Bitmap.createBitmap(b, r.left, r.top, r.width(), r.height()).asImageBitmap()
}

/** The name over a choice made by pictures (tap: its property popup). */
@Composable
private fun ChoiceTitle(label: String, path: String) {
    val host = com.subspace.stickerlab.ui.common.LocalPropHost.current
    Text(
        label, fontSize = 12.sp,
        modifier = Modifier.padding(start = 4.dp, top = 2.dp).then(if (host != null) Modifier.clip(RoundedCornerShape(6.dp)).clickable { host.open(path) } else Modifier),
    )
}

/** A choice as a picture over its name. */
@Composable
private fun PictureChoice(name: String, on: Boolean, height: androidx.compose.ui.unit.Dp, modifier: Modifier, onClick: () -> Unit, draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.clip(RoundedCornerShape(9.dp)).background(if (on) scheme.primaryContainer else scheme.surfaceContainerHighest)
            .border(if (on) 2.dp else 1.dp, if (on) scheme.primary else scheme.outlineVariant, RoundedCornerShape(9.dp)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().height(height).background(BEHIND), draw)
        Text(
            name, Modifier.padding(horizontal = 4.dp, vertical = 3.dp), fontSize = 10.sp, lineHeight = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) scheme.onPrimaryContainer else scheme.onSurface,
        )
    }
}

private val BEHIND = Color(0xFF2E2E38)

/** The random numbers of the particles shown in [ParticleColorPicker] (color, hue shift): spread out, as many particles would be. */
private val SAMPLES = listOf(0.1f to 0.65f, 0.62f to 0.15f, 0.36f to 0.9f, 0.88f to 0.4f)

/** How particles are colored: per way, four particles below each other, each from its birth (left) to its end (right). */
@Composable
internal fun ParticleColorPicker(el: Element, doc: AnimDoc, label: String, path: String, onPick: (Int) -> Unit) {
    val cur = el.particle("colorMode").roundToInt()
    val modes = ParticleSpecs.COLOR_MODES
    val rows = remember(el.particles, el.particleColors, el.particleDist, el.particleGradient, doc.inputs) {
        val grad = Variables.gradient(doc, el.particleGradient)
        modes.indices.map { m -> ParticleColors(el, grad, m).let { c -> SAMPLES.map { (u, h) -> List(13) { Color(c.at(it / 12f, u, h)) } } } }
    }
    ChoiceTitle(label, path)
    modes.indices.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            pair.forEach { m ->
                PictureChoice(modes[m], m == cur, 46.dp, Modifier.weight(1f), { onPick(m) }) {
                    val pad = 5.dp.toPx(); val gap = 2.5.dp.toPx()
                    val high = (size.height - 2 * pad - 3 * gap) / 4
                    rows[m].forEachIndexed { k, colors ->
                        drawRoundRect(
                            androidx.compose.ui.graphics.Brush.horizontalGradient(colors, pad, size.width - pad), androidx.compose.ui.geometry.Offset(pad, pad + k * (high + gap)),
                            Size(size.width - 2 * pad, high), androidx.compose.ui.geometry.CornerRadius(high / 2),
                        )
                    }
                }
            }
            if (pair.size == 1) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
        }
    }
    Text("Each line is a particle: birth on the left, end on the right.", Modifier.padding(start = 4.dp, bottom = 2.dp), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** What is picked for the particles' look: its picture ([picture] null = none), its name and what a tap opens. */
@Composable
internal fun LookCard(title: String, about: String, picture: ImageBitmap?, tint: Color?, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(12.dp)).background(scheme.secondaryContainer).clickable(onClick = onClick).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(56.dp).clip(RoundedCornerShape(9.dp)).background(BEHIND)) {
            val g = size.width * 0.78f
            if (picture == null) {
                drawLine(Color.White.copy(alpha = 0.35f), androidx.compose.ui.geometry.Offset(size.width * 0.35f, size.height / 2), androidx.compose.ui.geometry.Offset(size.width * 0.65f, size.height / 2), 2.dp.toPx())
                return@Canvas
            }
            val fit = g / maxOf(picture.width, picture.height); val pw = picture.width * fit; val ph = picture.height * fit
            drawImage(
                picture, dstOffset = IntOffset(((size.width - pw) / 2).roundToInt(), ((size.height - ph) / 2).roundToInt()),
                dstSize = IntSize(pw.roundToInt().coerceAtLeast(1), ph.roundToInt().coerceAtLeast(1)), colorFilter = tint?.let { ColorFilter.tint(it) },
            )
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSecondaryContainer)
            Text(about, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSecondaryContainer.copy(alpha = 0.75f))
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = scheme.onSecondaryContainer)
    }
}

/** The cards of a system's shape and its ready-made animation, as picked. */
@Composable
internal fun ParticleLookCards(el: Element, doc: AnimDoc, imageThumbs: Map<String, ImageBitmap>, onOpen: (Int) -> Unit) {
    val anim = el.particle("anim").roundToInt().coerceIn(0, AnimSheets.defs.size)
    val still = particlePicture(if (anim == 0) el else el.copy(particles = el.particles + ("anim" to 0f)), doc, imageThumbs)
    val color = blendColors(el, doc).first()
    LookCard(
        "Shape: ${ParticleSpecs.SHAPES.getOrElse(el.particle("shape").roundToInt()) { "?" }}",
        if (anim > 0) "Not used: the spritesheet stands in for it" else "Browse ${ParticleSpecs.SHAPES.size} shapes & textures",
        still.first, if (still.second) null else color.copy(alpha = if (anim > 0) 0.35f else 1f),
    ) { onOpen(0) }
    LookCard("Spritesheet: ${AnimSheets.defs.getOrNull(anim - 1)?.name ?: "none"}", "Browse ${AnimSheets.defs.size} animations", if (anim > 0) animPicture(anim) else null, null) { onOpen(2) }
}
