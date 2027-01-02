package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.CameraEnhance
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.ChangeHistory
import androidx.compose.material.icons.filled.DensityMedium
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.ScatterPlot
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.BorderOuter
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Animation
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
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Code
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
import androidx.compose.material.icons.filled.Straighten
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
    NodeLib.DEPTH_OUT -> look(Icons.Filled.Layers, 0xFF2F5F96)
    NodeLib.DEPTH -> look(Icons.Filled.Layers, 0xFF4A7FC0)
    NodeLib.TRAIL -> look(Icons.Filled.BlurOn, 0xFF8A5CC2)
    NodeLib.DISPLACE -> look(Icons.Filled.Waves, 0xFF3D8AC2)
    com.subspace.stickerlab.anim.ElementNow.MOTION -> look(Icons.Filled.Animation, 0xFFC2703D)
    NodeLib.BUFFER_WRITE -> look(Icons.Filled.Camera, 0xFF8A5CC2)
    NodeLib.BUFFER_READ -> look(Icons.Filled.Output, 0xFF8A5CC2)
    com.subspace.stickerlab.data.Grabs.STORE -> look(Icons.Filled.Camera, 0xFF2E9E6B)
    com.subspace.stickerlab.data.Grabs.READ -> look(Icons.Filled.Output, 0xFF2E9E6B)
    "texcoord" -> look(Icons.Filled.GridOn, 0xFF7B6BE0)
    "time" -> look(Icons.Filled.Schedule, 0xFFE0A21F)
    "loop" -> look(Icons.Filled.Loop, 0xFFE5802E)
    "value" -> look(Icons.Filled.Numbers, 0xFF8E8E8E)
    "rgb" -> look(Icons.Filled.Palette, 0xFFE0408A)
    "info" -> look(Icons.Filled.Fingerprint, 0xFFB0413E)
    com.subspace.stickerlab.anim.DataNodes.EDGE -> look(Icons.Filled.BorderOuter, 0xFF2EA8A0)
    com.subspace.stickerlab.anim.WarpNodes.DATA, com.subspace.stickerlab.anim.WarpNodes.FX -> look(Icons.Filled.Compress, 0xFFB0413E)
    com.subspace.stickerlab.anim.SourceNodes.SOURCE -> look(Icons.Filled.ContentCut, 0xFF29B6F6)
    com.subspace.stickerlab.anim.SourceNodes.SETTING -> look(Icons.Filled.Tune, 0xFF8A7BD8)
    com.subspace.stickerlab.anim.DataNodes.BONE -> look(Icons.Filled.AccountTree, 0xFFB0413E)
    com.subspace.stickerlab.anim.DataNodes.PSYS -> look(Icons.Filled.BubbleChart, 0xFFC0509E)
    com.subspace.stickerlab.anim.DataNodes.PART -> look(Icons.Filled.Adjust, 0xFFD9466F)
    // texture
    "noise" -> look(Icons.Filled.Grain, 0xFFC97B2E)
    "voronoi" -> look(Icons.Filled.Hexagon, 0xFFD99A3A)
    "wave" -> look(Icons.Filled.Waves, 0xFF3D8FD6)
    "gradient" -> look(Icons.Filled.Gradient, 0xFF9A6FD0)
    "checker" -> look(Icons.Filled.Grid4x4, 0xFF6E6E6E)
    "brick" -> look(Icons.Filled.ViewComfy, 0xFFB5523A)
    "magic" -> look(Icons.Filled.AutoAwesome, 0xFFC04CC9)
    "white_noise" -> look(Icons.Filled.BlurOn, 0xFF8A8A8A)
    "perlin" -> look(Icons.Filled.Terrain, 0xFFC98A4B)
    "curl_noise" -> look(Icons.Filled.Air, 0xFF4FA3C7)
    "cell_noise" -> look(Icons.Filled.BubbleChart, 0xFF5DB075)
    "marble" -> look(Icons.Filled.Texture, 0xFF8E93A6)
    "block_noise" -> look(Icons.Filled.GridView, 0xFFD0663A)
    "glitch_lines" -> look(Icons.Filled.Reorder, 0xFFD9466F)
    "scatter" -> look(Icons.Filled.ScatterPlot, 0xFFE0A21F)
    "wood" -> look(Icons.Filled.Park, 0xFF9A6234)
    "caustics" -> look(Icons.Filled.Pool, 0xFF2C8FC0)
    "ripples" -> look(Icons.Filled.WifiTethering, 0xFF3D8FD6)
    "hexagons" -> look(Icons.Filled.Hexagon, 0xFFE5932E)
    "triangles" -> look(Icons.Filled.ChangeHistory, 0xFF5B5FD6)
    "truchet" -> look(Icons.Filled.Gesture, 0xFF6E7BD0)
    "weave" -> look(Icons.Filled.GridOn, 0xFFC0604A)
    "dot_grid" -> look(Icons.Filled.Apps, 0xFFE0457B)
    "stripes" -> look(Icons.Filled.DensityMedium, 0xFF3478F6)
    "spiral" -> look(Icons.Filled.Cyclone, 0xFF8A3FFC)
    "rays" -> look(Icons.Filled.WbSunny, 0xFFE0A03A)
    "fish_scales" -> look(Icons.Filled.Waves, 0xFF2FA88F)
    "shape_field" -> look(Icons.Filled.Star, 0xFFC04CC9)
    "color_key" -> look(Icons.Filled.Colorize, 0xFF35B36A)
    "rgb_curves" -> look(Icons.Filled.ShowChart, 0xFFD05A8A)
    "color_balance" -> look(Icons.Filled.Balance, 0xFFC9822F)
    "replace_color" -> look(Icons.Filled.FindReplace, 0xFF7A62D0)
    "dither" -> look(Icons.Filled.Grain, 0xFF6B8BA4)
    "glare" -> look(Icons.Filled.FlashOn, 0xFFE0A800)
    "motion_blur" -> look(Icons.Filled.Speed, 0xFF3C8DDC)
    "lens" -> look(Icons.Filled.CameraEnhance, 0xFF2F9C95)
    "relief" -> look(Icons.Filled.Lightbulb, 0xFFB07B3E)
    "smooth_paint" -> look(Icons.Filled.Brush, 0xFFA255B8)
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
    "vector" -> look(Icons.Filled.OpenWith, 0xFF7B6BE0)
    "random_value" -> look(Icons.Filled.Casino, 0xFFB0413E)
    "repeat" -> look(Icons.Filled.Repeat, 0xFFB0413E)
    "swizzle", "color_to_vector" -> look(Icons.Filled.Shuffle, 0xFF7B6BE0)
    "switch" -> look(Icons.Filled.ToggleOn, 0xFF3E7CB0)
    "compare" -> look(Icons.Filled.Balance, 0xFF3E7CB0)
    "boolean_math" -> look(Icons.Filled.Rule, 0xFF3E7CB0)
    "exposure" -> look(Icons.Filled.Exposure, 0xFFD9A21F)
    "blackbody" -> look(Icons.Filled.LocalFireDepartment, 0xFFE0703A)
    com.subspace.stickerlab.anim.MotionNodes.STACK -> look(Icons.Filled.Animation, 0xFFC0509E)
    com.subspace.stickerlab.anim.MotionNodes.TRANSFORM -> look(Icons.Filled.OpenWith, 0xFFC0509E)
    com.subspace.stickerlab.anim.NodeRanges.TYPE, com.subspace.stickerlab.anim.NodeRanges.VTYPE -> look(Icons.Filled.Straighten, 0xFF3FA37A)
    com.subspace.stickerlab.data.Masks.NODE -> look(Icons.Filled.ContentCut, 0xFF2E9E6B)
    "map_range" -> look(Icons.Filled.SwapHoriz, 0xFF4A90C8)
    com.subspace.stickerlab.anim.FloatCurve.TYPE -> look(Icons.Filled.ShowChart, 0xFF4A90C8)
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
    com.subspace.stickerlab.anim.ShaderNode.TYPE -> look(Icons.Filled.Code, 0xFF2E7FB0)
    com.subspace.stickerlab.anim.CodeFn.TYPE -> look(Icons.Filled.Functions, 0xFF2E9FB0)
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
    com.subspace.stickerlab.anim.NodeCat.SPECIAL -> Color(0xFFF472B6)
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
    com.subspace.stickerlab.anim.NodeCat.SPECIAL -> Icons.Filled.AutoAwesome to "Special"
    com.subspace.stickerlab.anim.NodeCat.OUTPUT -> Icons.Filled.Output to "Output"
    com.subspace.stickerlab.anim.NodeCat.LAYOUT -> Icons.Filled.CropFree to "Layout"
}

/**
 * The add menu's tabs, each with its sub-headings and their nodes in the order they are looked for: what is used most first, what belongs
 * together side by side (four in a row).
 */
internal val NODE_MENU: Map<com.subspace.stickerlab.anim.NodeCat, List<Pair<String?, List<String>>>> = mapOf(
    com.subspace.stickerlab.anim.NodeCat.INPUT to listOf(
        "Element" to listOf("element", "picture", "element_motion", "info"),
        "Values" to listOf("value", "vector", "rgb", "random_value"),
        "Time & place" to listOf("time", "loop", "texcoord", "depth"),
        "Bones & particles" to listOf("bone_data", "particle_system", "particle_data"),
    ),
    com.subspace.stickerlab.anim.NodeCat.TEXTURE to listOf(
        "Image" to listOf("sample"),
        "Noise" to listOf("noise", "perlin", "voronoi", "cell_noise", "curl_noise", "white_noise", "block_noise", "glitch_lines"),
        "Gradients & shapes" to listOf("gradient", "wave", "shape_field", "scatter", "rays", "spiral"),
        "Patterns" to listOf("checker", "brick", "stripes", "dot_grid", "hexagons", "triangles", "weave", "truchet", "fish_scales"),
        "Materials" to listOf("marble", "wood", "caustics", "ripples", "magic"),
    ),
    com.subspace.stickerlab.anim.NodeCat.COLOR to listOf(
        "Mix & alpha" to listOf("mix_color", "alpha_over", "set_alpha", "mask"),
        "Adjust" to listOf("hsv", "bright_contrast", "exposure", "gamma", "rgb_curves", "color_balance", "invert", "rgb_to_bw"),
        "Replace" to listOf("color_ramp", "replace_color", "color_key", "blackbody"),
        "Few colors" to listOf("posterize", "dither"),
        "Channels" to listOf("separate_color", "combine_color"),
    ),
    com.subspace.stickerlab.anim.NodeCat.CONVERTER to listOf(
        "Numbers" to listOf("math", "map_range", "clamp", "normalize", "mix_value", "float_curve"),
        "Logic" to listOf("compare", "boolean_math", "switch"),
    ),
    com.subspace.stickerlab.anim.NodeCat.VECTOR to listOf(
        "Math" to listOf("vector_math", "mix_vector", "normalize_vector"),
        "Parts" to listOf("separate_xyz", "combine_xyz", "swizzle"),
        "Move & turn" to listOf("mapping", "vector_rotate", "transform_matrix"),
        "Fold & warp" to listOf("tile", "polar", "kaleidoscope", "twirl"),
    ),
    com.subspace.stickerlab.anim.NodeCat.FILTER to listOf(
        "Blur" to listOf("blur", "motion_blur", "smooth_paint"),
        "Light" to listOf("glare", "relief"),
        "Distort" to listOf("displace", "lens", "pixelate"),
        "Edges & picture" to listOf("filter", "dilate", "edge_distance", "bake"),
    ),
    com.subspace.stickerlab.anim.NodeCat.SPECIAL to listOf(
        "Stacks" to listOf("effects", "motion_stack", "repeat"),
        "Keep & share pictures" to listOf("trail", "buffer_write", "buffer_read", "grab_store", "grab_read"),
        "Code" to listOf("shader", "code_fn"),
    ),
    com.subspace.stickerlab.anim.NodeCat.OUTPUT to listOf(
        null to listOf("viewer", "depth_out"),
    ),
    com.subspace.stickerlab.anim.NodeCat.LAYOUT to listOf(
        null to listOf("reroute", "jump_in", "jump_out"),
    ),
)

/** The nodes of tab [cat] under their sub-headings ([NODE_MENU]; one not listed there: at the end). */
internal fun nodeSections(cat: com.subspace.stickerlab.anim.NodeCat): List<Pair<String?, List<com.subspace.stickerlab.anim.NodeDef>>> {
    val lib = com.subspace.stickerlab.anim.NodeLib
    val listed = NODE_MENU[cat].orEmpty().map { (head, ids) -> head to ids.mapNotNull(lib::def) }
    val seen = listed.flatMap { s -> s.second.map { it.id } }
    val rest = lib.all.filter { it.cat == cat && it.id !in seen && it.id != lib.OUTPUT }
    return if (rest.isEmpty()) listed else listed + ("More" to rest)
}

// ---- math operations: a symbol for each, in Blender's groups -----------------------------------

/** The symbol of Math operation [i] ([com.subspace.stickerlab.anim.NodeLib2.MATH] order). */
private val MATH_GLYPHS = listOf(
    "+", "−", "×", "÷", "×+", "xʸ", "log", "√", "1/√", "|x|", "eˣ",
    "min", "max", "<", ">", "±", "=", "s↓", "s↑",
    "≈", "⌊x⌋", "⌈x⌉", "trunc", ".x", "%", "mod", "↻", "⌗", "⇄",
    "sin", "cos", "tan", "asin", "acos", "atan", "atan2", "sinh", "cosh", "tanh",
    "°→r", "r→°",
)
/** The groups, the less used on top, the usual ones (Rounding, Functions) at the bottom. */
private val MATH_GROUPS = listOf("Conversion" to 39..40, "Trigonometric" to 29..38, "Comparison" to 11..18, "Rounding" to 19..28, "Functions" to 0..10)

/** The symbol of Vector math operation [i] ([com.subspace.stickerlab.anim.NodeLib2.VMATH] order). */
private val VMATH_GLYPHS = listOf(
    "+", "−", "×", "÷", "×+", "a⨯b", "proj", "refl", "a·b", "dist", "|v|", "×s", "v̂",
    "|x|", "min", "max", "⌊x⌋", "⌈x⌉", ".x", "mod", "↻", "⌗",
    "sin", "cos", "tan",
    "↺", "⤧",
)
private val VMATH_GROUPS = listOf("Trigonometric" to 22..24, "Rounding" to 13..21, "Vector" to 5..12, "Transform" to 25..26, "Functions" to 0..4)

/** The symbols and groups of node [type]'s operation choice, or null (a plain list). */
internal fun opGlyphs(type: String, key: String): Pair<List<String>, List<Pair<String, IntRange>>>? = when {
    key != "op" -> null
    type == "math" -> MATH_GLYPHS to MATH_GROUPS
    type == "vector_math" -> VMATH_GLYPHS to VMATH_GROUPS
    else -> null
}
