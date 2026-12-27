package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.ui.common.InfoButton

internal class Snip(val label: String, val text: String, val info: String)
internal class SnipGroup(val name: String, val icon: ImageVector, val color: Color, val items: List<Snip>)

private fun s(label: String, text: String, info: String) = Snip(label, text, info)

// ---- the groups (text is inserted as it is; a trailing newline starts a new line after it) -------------------

private val G_TIME = SnipGroup("Time", Icons.Filled.Schedule, Color(0xFF5B8DEF), listOf(
    s("iTime", "iTime", "Seconds into the loop"),
    s("Loop 0..1", "float loopT = fract(iTime / uLoop);\n", "Position in a loop of uLoop seconds (declare: uniform float uLoop; // @range 0.5 10 2 \"Loop\")"),
    s("Ping-pong", "float pp = 1.0 - abs(fract(iTime / uLoop) * 2.0 - 1.0);\n", "Goes 0 → 1 → 0 over the loop"),
    s("Sine wave", "sin(iTime * 6.2831853)", "One cycle per second"),
    s("Pulse", "(0.5 + 0.5 * sin(iTime * 6.2831853 * uSpeed))", "0..1 beat, uSpeed times a second"),
    s("Saw", "fract(iTime * uSpeed)", "Ramps 0 → 1, uSpeed times a second"),
    s("iFrame", "iFrame", "Frame number (60 fps)"),
    s("iTimeDelta", "iTimeDelta", "Seconds per frame"),
    s("iFrameRate", "iFrameRate", "Frames per second (60)"),
    s("Stepped time", "floor(iTime * 12.0) / 12.0", "Time in 12 fps steps (a choppy look)"),
))

private val G_POS = SnipGroup("Position", Icons.Filled.MyLocation, Color(0xFF3FB68B), listOf(
    s("uv", "vec2 uv = fragCoord / iResolution.xy;\n", "0..1 across the layer"),
    s("Centered", "vec2 p = (fragCoord - 0.5 * iResolution.xy) / iResolution.y;\n", "Centered, aspect-correct (about -0.5..0.5 tall)"),
    s("Centered -1..1", "vec2 q = (fragCoord * 2.0 - iResolution.xy) / min(iResolution.x, iResolution.y);\n", "Centered, -1..1 on the short side"),
    s("Polar", "vec2 pol = vec2(length(p), atan(p.y, p.x));\n", "Radius and angle of p (needs the centered p)"),
    s("iResolution", "iResolution.xy", "Layer size in pixels"),
    s("Aspect", "(iResolution.x / iResolution.y)", "Width / height"),
    s("One pixel", "(1.0 / iResolution.xy)", "The size of a pixel in uv units"),
    s("fragCoord", "fragCoord", "Pixel position"),
    s("iMouse", "iMouse.xy / iResolution.xy", "Mouse X / Y setting (0..1; needs Use mouse)"),
    s("Tile", "fract(uv * uTiles)", "Repeat the picture uTiles times"),
    s("Mirror", "abs(uv * 2.0 - 1.0)", "Mirrors both halves around the middle"),
))

private val G_TEX = SnipGroup("Texture", Icons.Filled.Image, Color(0xFFE8833A), listOf(
    s("Element", "vec4 src = texture(iChannel0, uv);\n", "The element's picture at uv"),
    s("Element rgb", "texture(iChannel0, uv).rgb", "Picture color only"),
    s("Element alpha", "texture(iChannel0, uv).a", "Picture alpha (the shape)"),
    s("Input 1..3", "texture(iChannel1, uv)", "Another input socket (noise when nothing is linked)"),
    s("Offset", "texture(iChannel0, uv + vec2(0.01, 0.0))", "Sample shifted sideways"),
    s("Wave warp", "texture(iChannel0, uv + vec2(sin(uv.y * 20.0 + iTime * 6.2831853) * 0.01, 0.0))", "Ripple the picture sideways"),
    s("Chromatic", "vec3(texture(iChannel0, uv + vec2(uAmount, 0.0)).r, texture(iChannel0, uv).g, texture(iChannel0, uv - vec2(uAmount, 0.0)).b)", "Split the colors apart (uniform float uAmount)"),
    s("Blur 4-tap", "(texture(iChannel0, uv + vec2(1.0, 0.0) / iResolution.xy) + texture(iChannel0, uv - vec2(1.0, 0.0) / iResolution.xy) + texture(iChannel0, uv + vec2(0.0, 1.0) / iResolution.xy) + texture(iChannel0, uv - vec2(0.0, 1.0) / iResolution.xy)) * 0.25", "Cheap blur"),
    s("Outline", "float edge = abs(texture(iChannel0, uv + vec2(0.004, 0.0)).a - texture(iChannel0, uv - vec2(0.004, 0.0)).a) + abs(texture(iChannel0, uv + vec2(0.0, 0.004)).a - texture(iChannel0, uv - vec2(0.0, 0.004)).a);\n", "How near the shape's edge (0 inside / outside)"),
    s("Pixelate", "texture(iChannel0, (floor(uv * uCells) + 0.5) / uCells)", "Blocks, uCells across"),
    s("Alpha over", "fragColor = vec4(col * a + src.rgb * (1.0 - a), a + src.a * (1.0 - a));\n", "Put col over the element (a = its amount)"),
))

private val G_SET = SnipGroup("Settings", Icons.Filled.Tune, Color(0xFF9B6BE8), listOf(
    s("Slider", "uniform float uAmount; // @range 0 1 0.5 \"Amount\"\n", "A slider: min max default \"Label\""),
    s("Whole number", "uniform int uCount; // @range 1 8 3 \"Count\"\n", "A number slider in steps of 1"),
    s("Two sliders", "uniform vec2 uCenter; // @range 0 1 0.5 0.5 \"Center\"\n", "X and Y"),
    s("Toggle", "uniform bool uOn; // @toggle on \"On\"\n", "On / off"),
    s("Color", "uniform vec3 uTint; // @color FF8040 \"Tint\"\n", "A color picker (vec4: with alpha)"),
    s("Choice", "uniform int uMode; // @choice \"Soft|Hard\" 0 \"Mode\"\n", "A pick from a list"),
    s("Speed", "uniform float uSpeed; // @range 0 8 1 \"Speed\"\n", "How fast it plays"),
    s("Loop length", "uniform float uLoop; // @range 0.5 10 2 \"Loop\"\n", "Seconds of a loop"),
    s("Seed", "uniform float uSeed; // @range 0 100 1 \"Seed\"\n", "Change the random look"),
))

private val G_MATH = SnipGroup("Math", Icons.Filled.Functions, Color(0xFF4FA3D9), listOf(
    s("PI / TAU", "const float PI = 3.14159265;\nconst float TAU = 6.2831853;\n", "Constants"),
    s("Remap", "float remap(float v, float a, float b, float c, float d) { return c + (v - a) * (d - c) / (b - a); }\n", "Map v from a..b to c..d"),
    s("Rotate", "mat2 rot(float a) { float c = cos(a), s = sin(a); return mat2(c, -s, s, c); }\n", "2D rotation matrix: p = rot(angle) * p"),
    s("Saturate", "float sat(float x) { return clamp(x, 0.0, 1.0); }\n", "Clamp to 0..1"),
    s("Smooth min", "float smin(float a, float b, float k) { float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0); return mix(b, a, h) - k * h * (1.0 - h); }\n", "Blends two distances (metaballs)"),
    s("Safe divide", "float sdiv(float a, float b) { return a / (abs(b) < 1e-5 ? 1e-5 : b); }\n", "Division that never hits zero"),
    s("Wrap", "float wrap(float x, float a, float b) { return a + mod(x - a, b - a); }\n", "Wraps x into a..b"),
    s("Luma", "float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }\n", "Brightness of a color"),
    s("Mix 3", "vec3 mix3(vec3 a, vec3 b, vec3 c, float t) { return t < 0.5 ? mix(a, b, t * 2.0) : mix(b, c, t * 2.0 - 1.0); }\n", "Blend through three colors"),
    s("Step window", "(step(a, x) - step(b, x))", "1 between a and b, else 0"),
))

private val G_SHAPE = SnipGroup("Shapes", Icons.Filled.Category, Color(0xFFE05D7A), listOf(
    s("Circle", "float sdCircle(vec2 p, float r) { return length(p) - r; }\n", "Distance to a circle (negative inside)"),
    s("Box", "float sdBox(vec2 p, vec2 b) { vec2 d = abs(p) - b; return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0); }\n", "Distance to a box (half size b)"),
    s("Rounded box", "float sdRBox(vec2 p, vec2 b, float r) { vec2 d = abs(p) - b + r; return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - r; }\n", "A box with round corners"),
    s("Line", "float sdLine(vec2 p, vec2 a, vec2 b) { vec2 pa = p - a, ba = b - a; float h = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0); return length(pa - ba * h); }\n", "Distance to a segment"),
    s("Ring", "abs(length(p) - uRadius) - uWidth", "Distance to a ring"),
    s("Triangle", "float sdTri(vec2 p, float r) { const float k = 1.7320508; p.x = abs(p.x) - r; p.y = p.y + r / k; if (p.x + k * p.y > 0.0) p = vec2(p.x - k * p.y, -k * p.x - p.y) / 2.0; p.x -= clamp(p.x, -2.0 * r, 0.0); return -length(p) * sign(p.y); }\n", "Distance to an equilateral triangle"),
    s("Fill", "(1.0 - smoothstep(0.0, 0.004, d))", "Shape mask from a distance d (soft edge)"),
    s("Outline", "(1.0 - smoothstep(0.0, 0.004, abs(d) - 0.004))", "Only the edge of a shape's distance d"),
    s("Glow", "(0.01 / max(abs(d), 0.001))", "A glow around the edge of a shape's distance d"),
    s("Union / cut", "min(d1, d2)", "min = union, max = intersection, max(d1, -d2) = cut out"),
))

private val G_COLOR = SnipGroup("Color", Icons.Filled.Palette, Color(0xFFD9A441), listOf(
    s("HSV → RGB", "vec3 hsv2rgb(vec3 c) { vec3 k = clamp(abs(mod(c.x * 6.0 + vec3(0.0, 4.0, 2.0), 6.0) - 3.0) - 1.0, 0.0, 1.0); return c.z * mix(vec3(1.0), k, c.y); }\n", "Hue 0..1, saturation, value → color"),
    s("RGB → HSV", "vec3 rgb2hsv(vec3 c) { vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0); vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g)); vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r)); float d = q.x - min(q.w, q.y); return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + 1e-10)), d / (q.x + 1e-10), q.x); }\n", "Color → hue, saturation, value"),
    s("Rainbow", "(0.5 + 0.5 * cos(6.2831853 * (t + vec3(0.0, 0.33, 0.67))))", "A cycling rainbow for a value t"),
    s("Palette", "vec3 pal(float t, vec3 a, vec3 b, vec3 c, vec3 d) { return a + b * cos(6.2831853 * (c * t + d)); }\n", "Inigo Quilez's cosine palette"),
    s("Grayscale", "vec3(dot(col, vec3(0.299, 0.587, 0.114)))", "Desaturate col"),
    s("Contrast", "((col - 0.5) * uContrast + 0.5)", "Contrast of col around gray"),
    s("Gamma", "pow(col, vec3(1.0 / 2.2))", "Linear → display"),
    s("Tint", "mix(col, uTint, uAmount)", "Blend col toward a color setting"),
    s("Gradient", "mix(uColorA, uColorB, uv.y)", "Top-to-bottom blend of two colors"),
    s("Vignette", "(1.0 - smoothstep(0.4, 0.9, length(uv - 0.5)))", "Darker toward the corners"),
))

private val G_NOISE = SnipGroup("Noise", Icons.Filled.Grain, Color(0xFF6C8EAD), listOf(
    s("Hash", "float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }\n", "Random 0..1 from a vec2"),
    s("Hash 2", "vec2 hash2(vec2 p) { p = vec2(dot(p, vec2(127.1, 311.7)), dot(p, vec2(269.5, 183.3))); return fract(sin(p) * 43758.5453); }\n", "Random vec2 from a vec2"),
    s("Value noise", "float vnoise(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f); return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y); }\n", "Smooth noise (needs Hash)"),
    s("FBM", "float fbm(vec2 p) { float v = 0.0, a = 0.5; for (int i = 0; i < 5; i++) { v += a * vnoise(p); p *= 2.0; a *= 0.5; } return v; }\n", "Layered noise (needs Value noise)"),
    s("Film grain", "((hash(fragCoord + fract(iTime) * 100.0) - 0.5) * uGrain)", "Flickering grain to add to a color"),
    s("Voronoi", "float voronoi(vec2 p) { vec2 i = floor(p), f = fract(p); float m = 8.0; for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) { vec2 g = vec2(float(x), float(y)); vec2 o = hash2(i + g); m = min(m, length(g + o - f)); } return m; }\n", "Distance to the nearest cell point (needs Hash 2)"),
    s("Looping noise", "vnoise(p + vec2(cos(loopT * 6.2831853), sin(loopT * 6.2831853)) * 2.0)", "Noise that comes back to the start after a loop (needs Loop 0..1)"),
))

private val G_EASE = SnipGroup("Easing", Icons.Filled.ShowChart, Color(0xFF43B0C4), listOf(
    s("Smoothstep", "t * t * (3.0 - 2.0 * t)", "Ease in and out of t (0..1)"),
    s("Smoother", "t * t * t * (t * (t * 6.0 - 15.0) + 10.0)", "A softer ease in and out"),
    s("Ease in", "t * t", "Starts slow"),
    s("Ease out", "1.0 - (1.0 - t) * (1.0 - t)", "Ends slow"),
    s("Bounce", "abs(sin(t * 3.14159265 * 3.0)) * (1.0 - t)", "A few bounces that settle"),
    s("Overshoot", "1.0 + 2.70158 * pow(t - 1.0, 3.0) + 1.70158 * pow(t - 1.0, 2.0)", "Goes past 1 and back (ease out back)"),
    s("Elastic", "pow(2.0, -10.0 * t) * sin((t * 10.0 - 0.75) * 2.0943951) + 1.0", "Springy settle"),
))

private val G_OUT = SnipGroup("Structure", Icons.Filled.Code, Color(0xFF7D8590), listOf(
    s("mainImage", "void mainImage(out vec4 fragColor, in vec2 fragCoord) {\n    vec2 uv = fragCoord / iResolution.xy;\n    vec4 src = texture(iChannel0, uv);\n    fragColor = src;\n}\n", "The entry point of a shader"),
    s("Result", "fragColor = vec4(col, 1.0);\n", "Write the result"),
    s("Keep shape", "fragColor = vec4(col * src.a, src.a);\n", "Result with the element's shape"),
    s("Define", "#define PI 3.14159265\n", "A named constant"),
    s("If", "if (cond) {\n    \n}\n", "A condition"),
    s("For loop", "for (int i = 0; i < 8; i++) {\n    \n}\n", "A counted loop"),
    s("Function", "float name(float x) {\n    return x;\n}\n", "A helper function"),
    s("Comment", "// ", "A note"),
))

private val G_BOLT = SnipGroup("Effects", Icons.Filled.Bolt, Color(0xFFE0B83A), listOf(
    s("Scanlines", "(0.9 + 0.1 * sin(fragCoord.y * 3.14159265))", "Darken every other pixel row"),
    s("Wobble", "uv + vec2(sin(uv.y * uFreq + iTime * 6.2831853), cos(uv.x * uFreq + iTime * 6.2831853)) * uAmount", "A wavy uv"),
    s("Zoom", "(uv - 0.5) / uZoom + 0.5", "Zoom around the middle"),
    s("Spin", "rot(iTime * 6.2831853 * uSpeed) * (uv - 0.5) + 0.5", "Rotate around the middle (needs Rotate)"),
    s("Swirl", "rot(length(p) * uTwist) * p", "A twist growing outward (needs Rotate, centered p)"),
    s("Kaleidoscope", "vec2 k = vec2(length(p), mod(atan(p.y, p.x), TAU / uSides)); k.y = abs(k.y - TAU / uSides * 0.5);\n", "Mirrored wedges of the centered p (needs PI / TAU)"),
))

private val G_FN = SnipGroup("Function", Icons.Filled.AutoAwesome, Color(0xFF2E9FB0), listOf(
    s("Skeleton", "float4 fx(float2 uv, float4 color) {\n    return color;\n}\n", "The last function is the node"),
    s("@in number", "// @in amount 0 1 0.5 \"Amount\"\n", "A number input: name min max default \"Label\""),
    s("@in color", "// @in tint color FF8040 \"Tint\"\n", "A color input"),
    s("uv param", "float2 uv", "The pixel's place (0..1)"),
    s("color param", "float4 color", "The element's color"),
    s("float param", "float amount", "A number input (wire or type it)"),
    s("float3 param", "float3 pos", "A vector input"),
    s("Return color", "return float4(color.rgb, color.a);\n", "Give back a color"),
))

// ---- HLSL ---------------------------------------------------------------------------------------------------------

private val H_TIME = SnipGroup("Time", Icons.Filled.Schedule, Color(0xFF5B8DEF), listOf(
    s("time", "time", "Seconds into the loop (also Time, gTime, u_time)"),
    s("Sine wave", "sin(time * 6.2831853)", "One cycle per second"),
    s("Loop 0..1", "float loopT = frac(time / uLoop);\n", "Position in a loop (declare uLoop as a setting)"),
    s("Ping-pong", "float pp = 1.0 - abs(frac(time / uLoop) * 2.0 - 1.0);\n", "Goes 0 → 1 → 0"),
))

private val H_POS = SnipGroup("Position", Icons.Filled.MyLocation, Color(0xFF3FB68B), listOf(
    s("uv", "uv", "0..1 across the layer (the pixel shader's TEXCOORD0)"),
    s("resolution", "resolution", "Layer size (float2)"),
    s("Centered", "float2 p = (uv - 0.5) * float2(resolution.x / resolution.y, 1.0);\n", "Centered, aspect-correct"),
    s("Pixel", "(1.0 / resolution)", "One pixel in uv units"),
))

private val H_TEX = SnipGroup("Texture", Icons.Filled.Image, Color(0xFFE8833A), listOf(
    s("Declare", "Texture2D tex : register(t0);\nSamplerState smp : register(s0);\n", "The element's picture"),
    s("Sample", "tex.Sample(smp, uv)", "Picture at uv"),
    s("Offset", "tex.Sample(smp, uv + float2(0.01, 0.0))", "Sample shifted sideways"),
    s("Alpha", "tex.Sample(smp, uv).a", "The shape"),
))

private val H_SET = SnipGroup("Settings", Icons.Filled.Tune, Color(0xFF9B6BE8), listOf(
    s("cbuffer", "cbuffer Settings : register(b0) {\n    \n}\n", "Where settings live"),
    s("Slider", "float uAmount; // @range 0 1 0.5 \"Amount\"\n", "Inside a cbuffer"),
    s("Color", "float3 uTint; // @color FF8040 \"Tint\"\n", "Inside a cbuffer"),
    s("Toggle", "bool uOn; // @toggle on \"On\"\n", "Inside a cbuffer"),
))

private val H_MATH = SnipGroup("Math", Icons.Filled.Functions, Color(0xFF4FA3D9), listOf(
    s("PI / TAU", "static const float PI = 3.14159265;\nstatic const float TAU = 6.2831853;\n", "Constants"),
    s("Hash", "float hash(float2 p) { return frac(sin(dot(p, float2(127.1, 311.7))) * 43758.5453); }\n", "Random 0..1"),
    s("Rotate", "float2 rot(float2 p, float a) { float c = cos(a), s = sin(a); return float2(c * p.x - s * p.y, s * p.x + c * p.y); }\n", "Rotate a point"),
    s("Luma", "dot(c.rgb, float3(0.299, 0.587, 0.114))", "Brightness of c"),
    s("Output", "return float4(col, 1.0);\n", "Give back the color"),
))

private val GLSL_ALL = listOf(G_TIME, G_POS, G_TEX, G_SET, G_MATH, G_SHAPE, G_COLOR, G_NOISE, G_EASE, G_BOLT, G_OUT)
private val HLSL_ALL = listOf(H_TIME, H_POS, H_TEX, H_SET, H_MATH)
private val FN_ALL = listOf(G_FN, G_TIME, G_POS, G_TEX, G_MATH, G_SHAPE, G_COLOR, G_NOISE, G_EASE)

/**
 * The snippet menu, laid out like the add-node menu: a title with a search, the groups as colored
 * chips in two rows, the snippets as tiles in two columns (their text in monospace, "?" = what it
 * is). Tapping a tile inserts it at the code field's cursor; the menu stays open for the next one.
 */
@Composable
internal fun SnippetLibrary(hlsl: Boolean, asFunction: Boolean, insert: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var group by remember { mutableIntStateOf(0) }
    val groups = when { asFunction -> FN_ALL; hlsl -> HLSL_ALL; else -> GLSL_ALL }
    val g = groups[group.coerceIn(0, groups.size - 1)]
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainerLow).border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), shape),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.AutoAwesome, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            Text("Snippets", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
            Text("${groups.sumOf { it.items.size }} ready-made pieces", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp).weight(1f))
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (open) "Fold up" else "Open", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (open) {
            MenuSearchField(query, { query = it }, "Search snippets", Modifier.fillMaxWidth().padding(horizontal = 10.dp))
            if (query.isBlank()) {
                val half = (groups.size + 1) / 2
                Column(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (rowGroups in listOf(groups.take(half), groups.drop(half))) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (gr in rowGroups) {
                            val on = gr === g
                            val light = lerp(gr.color, Color.White, 0.2f)
                            Row(
                                Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .border(if (on) 2.dp else 1.dp, if (on) light else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                    .clickable { group = groups.indexOf(gr) }.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(gr.icon, null, Modifier.size(15.dp), tint = light)
                                Text(gr.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = light, modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                    }
                }
            } else Spacer(Modifier.height(6.dp))
            val find = com.subspace.stickerlab.data.SearchWords(query)
            val shown: List<Pair<SnipGroup, Snip>> =
                if (query.isBlank()) g.items.map { g to it }
                else groups.flatMap { gr -> gr.items.filter { find.rank(listOf(it.label), it.info) > 0 || it.text.contains(query, true) }.map { gr to it } }
            Column(
                Modifier.fillMaxWidth().heightIn(max = 250.dp).verticalScroll(rememberScrollState()).padding(horizontal = 10.dp).padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (shown.isEmpty()) Text("No snippet matches.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                for (pair in shown.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((gr, sn) in pair) Box(Modifier.weight(1f)) { SnipTile(gr, sn, showGroup = query.isNotBlank()) { insert(sn.text) } }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** One snippet: a tile washed in its group's color, the name, the start of its code, "?" for what it is. */
@Composable
private fun SnipTile(gr: SnipGroup, sn: Snip, showGroup: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    Row(
        Modifier.fillMaxWidth().height(54.dp).clip(shape)
            .background(Brush.linearGradient(0f to base, 0.38f to base, 1f to gr.color.copy(alpha = 0.28f), start = Offset(0f, 0f), end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick).padding(start = 8.dp, end = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(gr.icon, null, Modifier.size(20.dp), tint = lerp(gr.color, Color.White, 0.25f))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(sn.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (showGroup) gr.name else sn.text.trim().lineSequence().first(),
                fontSize = 9.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (showGroup) lerp(gr.color, Color.White, 0.2f) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        InfoButton(sn.info)
    }
}
