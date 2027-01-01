package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tonality
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.ElementBlend

/** How the element mixes with what is behind it, as a Compose blend mode (for the sample tiles). */
private fun composeBlend(b: ElementBlend): BlendMode = when (b) {
    ElementBlend.NORMAL -> BlendMode.SrcOver
    ElementBlend.MULTIPLY -> BlendMode.Multiply
    ElementBlend.SCREEN -> BlendMode.Screen
    ElementBlend.OVERLAY -> BlendMode.Overlay
    ElementBlend.ADD -> BlendMode.Plus
    ElementBlend.MULTIPLY_ADD -> BlendMode.ColorDodge
    ElementBlend.SOFT_LIGHT -> BlendMode.Softlight
    ElementBlend.DARKEN -> BlendMode.Darken
    ElementBlend.LIGHTEN -> BlendMode.Lighten
    ElementBlend.DIFFERENCE -> BlendMode.Difference
    ElementBlend.COLOR -> BlendMode.Color
    ElementBlend.HUE -> BlendMode.Hue
    ElementBlend.LUMINOSITY -> BlendMode.Luminosity
}

private fun blendIcon(b: ElementBlend): ImageVector = when (b) {
    ElementBlend.NORMAL -> Icons.Filled.Layers
    ElementBlend.MULTIPLY -> Icons.Filled.Brightness4
    ElementBlend.SCREEN -> Icons.Filled.LightMode
    ElementBlend.OVERLAY -> Icons.Filled.Contrast
    ElementBlend.ADD -> Icons.Filled.WbSunny
    ElementBlend.MULTIPLY_ADD -> Icons.Filled.LibraryAdd
    ElementBlend.SOFT_LIGHT -> Icons.Filled.Gradient
    ElementBlend.DARKEN -> Icons.Filled.Brightness4
    ElementBlend.LIGHTEN -> Icons.Filled.Brightness7
    ElementBlend.DIFFERENCE -> Icons.Filled.Exposure
    ElementBlend.COLOR -> Icons.Filled.Palette
    ElementBlend.HUE -> Icons.Filled.ColorLens
    ElementBlend.LUMINOSITY -> Icons.Filled.BrightnessMedium
}

/** What each mode does, in one line. */
fun blendHint(b: ElementBlend): String = when (b) {
    ElementBlend.NORMAL -> "Normal: drawn over what is behind it."
    ElementBlend.MULTIPLY -> "Multiply: darkens like ink; white disappears, black stays black."
    ElementBlend.SCREEN -> "Screen: lightens like light; black disappears, white stays white."
    ElementBlend.OVERLAY -> "Overlay: more contrast; darks get darker, lights lighter."
    ElementBlend.ADD -> "Add: adds light (glows, fire, sparks); black disappears."
    ElementBlend.MULTIPLY_ADD -> "Multiply add: light in the colors of what it falls on; black behind stays black, black itself disappears."
    ElementBlend.SOFT_LIGHT -> "Soft light: a gentle Overlay, like a soft lamp."
    ElementBlend.DARKEN -> "Darken: keeps whichever is darker, pixel by pixel."
    ElementBlend.LIGHTEN -> "Lighten: keeps whichever is lighter, pixel by pixel."
    ElementBlend.DIFFERENCE -> "Difference: inverts what is behind where it is bright (psychedelic)."
    ElementBlend.COLOR -> "Color: paints its color onto what is behind, keeping that brightness."
    ElementBlend.HUE -> "Hue: only its hue; saturation and brightness come from behind."
    ElementBlend.LUMINOSITY -> "Luminosity: only its brightness; the colors come from behind."
}

/**
 * Blend mode tiles: every mode with a sample (an orange-to-white shape mixed over a dark-to-light
 * rainbow, so the difference shows), an icon and its name. The chosen mode is outlined and
 * explained below.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlendTiles(current: ElementBlend, onPick: (ElementBlend) -> Unit) {
    val c = MaterialTheme.colorScheme
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ElementBlend.entries.forEach { b ->
            val sel = b == current
            val shape = RoundedCornerShape(10.dp)
            Column(
                Modifier.width(70.dp).clip(shape)
                    .background(if (sel) c.primaryContainer else c.surfaceVariant.copy(alpha = 0.55f))
                    .border(if (sel) 2.dp else 1.dp, if (sel) c.primary else c.outlineVariant, shape)
                    .clickable { onPick(b) }.padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BlendSample(b)
                Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(blendIcon(b), null, Modifier.size(12.dp), tint = if (sel) c.primary else c.onSurfaceVariant)
                    Spacer(Modifier.width(3.dp))
                    Text(
                        b.label, fontSize = 10.sp, lineHeight = 11.sp, maxLines = 1, textAlign = TextAlign.Center,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
    Hint(blendHint(current))
}

/** The sample of one mode: backdrop stripes and a blended disc on top. */
@Composable
private fun BlendSample(b: ElementBlend) {
    Box(Modifier.fillMaxWidth().padding(1.dp).clip(RoundedCornerShape(7.dp))) {
        Canvas(
            Modifier.size(62.dp, 40.dp)
                // its own layer, so the disc mixes with the backdrop drawn just before it
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        ) {
            // backdrop: a rainbow from left to right, dark at the bottom
            drawRect(Brush.horizontalGradient(listOf(Color(0xFF2962FF), Color(0xFF00C853), Color(0xFFFFD600), Color(0xFFD50000))))
            drawRect(Brush.verticalGradient(listOf(Color(0x00000000), Color(0xCC000000))))
            // the "element": orange in the middle, white at the edge
            val r = size.height * 0.42f
            drawCircle(
                Brush.radialGradient((if (b == ElementBlend.MULTIPLY_ADD) listOf(Color(0xFF80451F), Color(0xFF80451F), Color(0xFF808080)) else listOf(Color(0xFFFF8A3D), Color(0xFFFF8A3D), Color(0xFFFFFFFF))), Offset(size.width / 2, size.height / 2), r),
                r, Offset(size.width / 2, size.height / 2), blendMode = composeBlend(b),
            )
        }
    }
}
