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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.AnimSheets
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
    val scheme = MaterialTheme.colorScheme
    val host = com.subspace.stickerlab.ui.common.LocalPropHost.current
    val cur = particleBlendIndex(el)
    val anim = el.particle("anim").roundToInt().coerceIn(0, AnimSheets.defs.size)
    val shape = el.particle("shape").roundToInt()
    val sticker = if (anim == 0 && shape == ParticleSpecs.SHAPE_STICKER) doc.element(el.particleSprite)?.let { imageThumbs[it.image] } else null
    // a shape is white and gets the particle's color; a sticker or an animation has its own
    val own = anim > 0 || sticker != null
    val picture: ImageBitmap = when {
        anim > 0 -> remember(anim) {
            val b = AnimSheets.bitmap(anim - 1); val r = SpriteSheets.cell(AnimSheets.SHEET, b.width, b.height, AnimSheets.SHEET.count / 3)
            android.graphics.Bitmap.createBitmap(b, r.left, r.top, r.width(), r.height()).asImageBitmap()
        }
        sticker != null -> sticker
        else -> shapeImage(if (shape == ParticleSpecs.SHAPE_STICKER) 0 else shape.coerceIn(ParticleSpecs.SHAPES.indices))
    }
    val colors = remember(el.particles, el.particleColors, el.particleGradient, doc.inputs) { blendColors(el, doc) }
    Text(
        label, fontSize = 12.sp,
        modifier = Modifier.padding(start = 4.dp, top = 2.dp).then(if (host != null) Modifier.clip(RoundedCornerShape(6.dp)).clickable { host.open(path) } else Modifier),
    )
    PARTICLE_BLENDS.indices.chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            row.forEach { i ->
                val on = i == cur
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).background(if (on) scheme.primaryContainer else scheme.surfaceContainerHighest)
                        .border(if (on) 2.dp else 1.dp, if (on) scheme.primary else scheme.outlineVariant, RoundedCornerShape(9.dp)).clickable { onPick(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.fillMaxWidth().height(58.dp).background(Color(0xFF2E2E38))) {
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
                    Text(
                        PARTICLE_BLENDS[i].first, Modifier.padding(vertical = 3.dp), fontSize = 10.sp, lineHeight = 11.sp, maxLines = 1,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) scheme.onPrimaryContainer else scheme.onSurface,
                    )
                }
            }
        }
    }
}
