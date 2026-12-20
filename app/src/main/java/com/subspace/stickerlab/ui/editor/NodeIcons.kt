package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurCircular
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Cyclone
import androidx.compose.material.icons.filled.Deblur
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Grid4x4
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InvertColors
import androidx.compose.material.icons.filled.JoinFull
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Output
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stairs
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tonality
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewComfy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.anim.NodeDef
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.TrackHint
import com.subspace.stickerlab.ui.common.SliderTrack

/*
 * How nodes look in the editor: an icon and a color per node (the add menu's badges), and the
 * slider tracks of node values, chosen like the Effects tab's ([trackOf], [sliderKindOf]) so a
 * value shows what it drives.
 */

/** A node's icon and its own color (in its category's family, so neighbours differ). */
internal class NodeLook(val icon: ImageVector, val color: Color)

private fun look(icon: ImageVector, c: Long) = NodeLook(icon, Color(c))

/** The icon and color of node kind [d]. */
internal fun nodeLook(d: NodeDef): NodeLook = when (d.id) {
    // input
    "element" -> look(Icons.Filled.Image, 0xFFE0524D)
    NodeLib.PICTURE -> look(Icons.Filled.Collections, 0xFFD9466F)
    "texcoord" -> look(Icons.Filled.GridOn, 0xFF7B6BE0)
    "time" -> look(Icons.Filled.Schedule, 0xFFE0A21F)
    "loop" -> look(Icons.Filled.Loop, 0xFFE5802E)
    "value" -> look(Icons.Filled.Numbers, 0xFF8E8E8E)
    "rgb" -> look(Icons.Filled.Palette, 0xFFE0408A)
    "info" -> look(Icons.Filled.Fingerprint, 0xFFB0413E)
    // texture
    "noise" -> look(Icons.Filled.Grain, 0xFFC97B2E)
    "voronoi" -> look(Icons.Filled.Hexagon, 0xFFD99A3A)
    "wave" -> look(Icons.Filled.Waves, 0xFF3D8FD6)
    "gradient" -> look(Icons.Filled.Gradient, 0xFF9A6FD0)
    "checker" -> look(Icons.Filled.Grid4x4, 0xFF6E6E6E)
    "brick" -> look(Icons.Filled.ViewComfy, 0xFFB5523A)
    "magic" -> look(Icons.Filled.AutoAwesome, 0xFFC04CC9)
    "white_noise" -> look(Icons.Filled.BlurOn, 0xFF8A8A8A)
    "sample" -> look(Icons.Filled.Colorize, 0xFF2EA8A0)
    // color
    "mix_color" -> look(Icons.Filled.JoinFull, 0xFFB8A12C)
    "alpha_over" -> look(Icons.Filled.Layers, 0xFF5E8DD6)
    "set_alpha" -> look(Icons.Filled.Opacity, 0xFF5AA0D8)
    "hsv" -> look(Icons.Filled.ColorLens, 0xFFE0408A)
    "bright_contrast" -> look(Icons.Filled.Brightness6, 0xFFD9A21F)
    "gamma" -> look(Icons.Filled.Tonality, 0xFFA88B3A)
    "invert" -> look(Icons.Filled.InvertColors, 0xFF5A5AD6)
    "rgb_to_bw" -> look(Icons.Filled.FilterBAndW, 0xFF6A6A6A)
    "posterize" -> look(Icons.Filled.Stairs, 0xFFD07A3A)
    NodeLib.COLOR_RAMP -> look(Icons.Filled.LinearScale, 0xFFE05A8A)
    // converter
    "math" -> look(Icons.Filled.Calculate, 0xFF3E7CB0)
    "vector_math" -> look(Icons.Filled.Functions, 0xFF6C4FB8)
    "map_range" -> look(Icons.Filled.SwapHoriz, 0xFF4A90C8)
    "clamp" -> look(Icons.Filled.Compress, 0xFF3E9CB0)
    "mix_value" -> look(Icons.Filled.Tune, 0xFF5A7CC8)
    "mix_vector" -> look(Icons.Filled.MergeType, 0xFF7B6BE0)
    "separate_color" -> look(Icons.Filled.CallSplit, 0xFFC9B12C)
    "combine_color" -> look(Icons.Filled.CallMerge, 0xFFC9B12C)
    "separate_xyz" -> look(Icons.Filled.CallSplit, 0xFF7B6BE0)
    "combine_xyz" -> look(Icons.Filled.CallMerge, 0xFF7B6BE0)
    // vector
    "mapping" -> look(Icons.Filled.Transform, 0xFF6C4FB8)
    "vector_rotate" -> look(Icons.Filled.RotateRight, 0xFF8A5FD0)
    "polar" -> look(Icons.Filled.TrackChanges, 0xFF5F6FD0)
    "kaleidoscope" -> look(Icons.Filled.FilterVintage, 0xFFB04FB8)
    "tile" -> look(Icons.Filled.GridView, 0xFF5E58B8)
    "twirl" -> look(Icons.Filled.Cyclone, 0xFF7E4FD0)
    // filter
    "blur" -> look(Icons.Filled.BlurCircular, 0xFF2E8F86)
    "bake" -> look(Icons.Filled.Camera, 0xFF3A9A7A)
    "filter" -> look(Icons.Filled.Deblur, 0xFF2EA0B0)
    "pixelate" -> look(Icons.Filled.Apps, 0xFF2EB09A)
    "dilate" -> look(Icons.Filled.OpenInFull, 0xFF2E8FA6)
    NodeLib.EFFECTS -> look(Icons.Filled.Layers, 0xFF7A4FD0)
    // output / layout
    NodeLib.OUTPUT -> look(Icons.Filled.Output, 0xFF5A5A5A)
    NodeLib.VIEWER -> look(Icons.Filled.Visibility, 0xFF3F9A5A)
    NodeLib.REROUTE -> look(Icons.Filled.AltRoute, 0xFF4A4A4A)
    com.subspace.stickerlab.data.NodeGraph.JUMP_IN, com.subspace.stickerlab.data.NodeGraph.JUMP_OUT -> look(Icons.Filled.Bolt, 0xFFB8A12C)
    else -> look(Icons.Filled.Tune, d.cat.color)
}

/** A node's icon on a rounded badge in its color (a light-to-full gradient), the icon white. */
@Composable
internal fun NodeBadge(d: NodeDef, size: Dp = 30.dp, modifier: Modifier = Modifier) {
    val l = nodeLook(d)
    val shape = RoundedCornerShape(size * 0.28f)
    Box(
        modifier.size(size)
            .background(Brush.linearGradient(listOf(lerp(l.color, Color.White, 0.28f), l.color), Offset.Zero, Offset.Infinite), shape)
            .border(1.dp, Color.Black.copy(alpha = 0.18f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(l.icon, null, Modifier.size(size * 0.62f), tint = Color.White)
    }
}

// ---- slider tracks of node values ----------------------------------------------------------------

/** The track of an input named [label] (socket [key]), as the Effects tab would draw it. */
internal fun nodeTrackHint(key: String, label: String): TrackHint = com.subspace.stickerlab.anim.NodeValues.trackHint(key, label)

private fun channel(c: Long) = SliderTrack { s, _, _, _ ->
    drawRect(Brush.horizontalGradient(listOf(Color.Black, Color(c)), 0f, s.width), size = s)
}

private val RED = channel(0xFFFF2A2A)
private val GREEN = channel(0xFF2AE02A)
private val BLUE = channel(0xFF3A6BFF)

/** The slider track of an input named [label] (socket [key]): channels in their color, the rest by [nodeTrackHint]. */
internal fun nodeTrack(key: String, label: String): SliderTrack = when (label) {
    "Red" -> RED
    "Green" -> GREEN
    "Blue" -> BLUE
    else -> trackOf(nodeTrackHint(key, label))
}

/** A category's light color (header icons, the add menu's chips and tiles), from the design. */
internal fun catLight(c: com.subspace.stickerlab.anim.NodeCat): Color = when (c) {
    com.subspace.stickerlab.anim.NodeCat.INPUT -> Color(0xFFF87171)
    com.subspace.stickerlab.anim.NodeCat.TEXTURE -> Color(0xFFFB923C)
    com.subspace.stickerlab.anim.NodeCat.COLOR -> Color(0xFFFACC15)
    com.subspace.stickerlab.anim.NodeCat.CONVERTER -> Color(0xFF60A5FA)
    com.subspace.stickerlab.anim.NodeCat.VECTOR -> Color(0xFFB69DF8)
    com.subspace.stickerlab.anim.NodeCat.FILTER -> Color(0xFF2DD4BF)
    com.subspace.stickerlab.anim.NodeCat.OUTPUT -> Color(0xFFD4D4D8)
    com.subspace.stickerlab.anim.NodeCat.LAYOUT -> Color(0xFFA1A1AA)
}

/** A category's chip in the add menu: its icon and name (Converter shows as Math). */
internal fun catChip(c: com.subspace.stickerlab.anim.NodeCat): Pair<androidx.compose.ui.graphics.vector.ImageVector, String> = when (c) {
    com.subspace.stickerlab.anim.NodeCat.INPUT -> Icons.Filled.Layers to "Input"
    com.subspace.stickerlab.anim.NodeCat.TEXTURE -> Icons.Filled.Grain to "Texture"
    com.subspace.stickerlab.anim.NodeCat.COLOR -> Icons.Filled.Palette to "Color"
    com.subspace.stickerlab.anim.NodeCat.CONVERTER -> Icons.Filled.Calculate to "Math"
    com.subspace.stickerlab.anim.NodeCat.VECTOR -> Icons.Filled.Functions to "Vector"
    com.subspace.stickerlab.anim.NodeCat.FILTER -> Icons.Filled.BlurOn to "Filter"
    com.subspace.stickerlab.anim.NodeCat.OUTPUT -> Icons.Filled.Output to "Output"
    com.subspace.stickerlab.anim.NodeCat.LAYOUT -> Icons.Filled.CropFree to "Layout"
}

/** Sub-headings inside a category of the add menu (the Texture nodes); others have none. */
internal fun nodeSubgroup(id: String): String? = when (id) {
    "noise", "voronoi", "wave", "magic", "white_noise" -> "Procedural"
    "gradient", "checker", "brick", "sample" -> "Pattern & image"
    else -> null
}
