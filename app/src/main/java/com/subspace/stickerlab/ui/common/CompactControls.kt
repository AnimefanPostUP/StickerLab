package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin

/**
 * How a slider's track looks. [paint] draws the background illustrating the parameter
 * (gradient, pattern) into the track area; [t] = value position 0..1, [zeroT] = position of the
 * neutral value. With [dim], everything outside zero..value is dimmed, so every slider reads as
 * a fill slider.
 */
class SliderTrack(
    val dim: Boolean = true,
    val paint: DrawScope.(size: Size, t: Float, zeroT: Float, accent: Color) -> Unit,
)

/** Track presets: each one shows what the parameter does. */
object Tracks {
    private fun gradient(vararg colors: Long) = SliderTrack { s, _, _, _ ->
        drawRect(Brush.horizontalGradient(colors.map { Color(it) }, 0f, s.width), size = s)
    }

    /** Plain fill in the theme's accent color. */
    val Plain = SliderTrack(dim = false) { s, t, z, accent ->
        drawRect(accent.copy(alpha = 0.16f), size = s)
        val a = minOf(t, z) * s.width; val b = maxOf(t, z) * s.width
        drawRect(accent.copy(alpha = 0.75f), Offset(a, 0f), Size(b - a, s.height))
    }

    val Exposure = gradient(0xFF5A5A5A, 0xFFFFFFFF)
    val Shadows = gradient(0xFF8A8A8A, 0xFF000000)
    val Highlights = gradient(0xFF8A8A8A, 0xFFFFFFFF)
    val PaperWhite = gradient(0xFFC9AE8C, 0xFFE6DDD2, 0xFFFFFFFF)
    val Temperature = gradient(0xFF4C8DFF, 0xFFE8E8E8, 0xFFFF9A3C)
    val Tint = gradient(0xFF9EE6A8, 0xFFEDEDED, 0xFFF2A8E8)
    val Hue = gradient(
        0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000,
        0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF,
    )
    val Saturation = gradient(0xFF8C8C8C, 0xFFFF1A1A)

    /** A soft edge that gets crisper (with a light overshoot) to the right. */
    val Sharpen = SliderTrack { s, _, _, _ ->
        val n = 48
        for (i in 0 until n) {
            val f = i / (n - 1f)
            val x0 = s.width * i / n
            val cw = s.width / n + 1f
            // upper half: dark | light step, its softness shrinking with f
            val k = 2 + (f * 10).toInt()
            for (j in 0 until k) {
                val t = j / (k - 1f)
                val v = (0.25f + 0.6f * t) + if (f > 0.5f && j == k - 1) 0.1f * (f - 0.5f) * 2 else 0f
                drawRect(Color(v.coerceIn(0f, 1f), v.coerceIn(0f, 1f), v.coerceIn(0f, 1f)), Offset(x0, s.height * j / k), Size(cw, s.height / k + 1f))
            }
        }
    }

    /** Gray grain that fades out to the right. */
    val Noise = SliderTrack { s, _, _, _ ->
        drawRect(Color(0xFF9A9A9A), size = s)
        var seed = 11
        val c = 2.5f * density
        var y = 0f
        while (y < s.height) {
            var x = 0f
            while (x < s.width) {
                seed = (seed * 1103515245 + 12345) and 0x7fffffff
                val f = 1f - x / s.width
                val v = 0.6f + ((seed % 1000) / 1000f - 0.5f) * 0.6f * f
                drawRect(Color(v, v, v), Offset(x, y), Size(c, c))
                x += c
            }
            y += c
        }
    }

    /** Colored speckles that fade out to the right. */
    val ColorNoise = SliderTrack { s, _, _, _ ->
        drawRect(Color(0xFF9A9A9A), size = s)
        var seed = 5
        val c = 2.5f * density
        var y = 0f
        while (y < s.height) {
            var x = 0f
            while (x < s.width) {
                val f = 1f - x / s.width
                seed = (seed * 1103515245 + 12345) and 0x7fffffff
                val r = ((seed % 1000) / 1000f - 0.5f) * f
                seed = (seed * 1103515245 + 12345) and 0x7fffffff
                val g = ((seed % 1000) / 1000f - 0.5f) * f
                drawRect(Color((0.6f + r).coerceIn(0f, 1f), (0.6f + g).coerceIn(0f, 1f), (0.6f - r - g).coerceIn(0f, 1f)), Offset(x, y), Size(c, c))
                x += c
            }
            y += c
        }
    }

    /** A rainbow that gets more finely stepped to the right (more colors). */
    val Levels = SliderTrack { s, _, _, _ ->
        val cols = listOf(0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF1E88E5, 0xFF8E24AA).map { Color(it) }
        val n = 64
        for (i in 0 until n) {
            val f = i / (n - 1f)
            val steps = 2 + (f * 14).toInt()
            val qf = (f * steps).toInt().coerceAtMost(steps - 1) / (steps - 1f)
            val pos = qf * (cols.size - 1)
            val a = pos.toInt().coerceAtMost(cols.size - 2)
            val c = androidx.compose.ui.graphics.lerp(cols[a], cols[a + 1], pos - a)
            drawRect(c, Offset(s.width * i / n, 0f), Size(s.width / n + 1f, s.height))
        }
    }

    /** Two bars from gray: the upper one brightens, the lower one darkens. */
    val Contrast = SliderTrack { s, _, _, _ ->
        val g = listOf(Color(0xFF808080))
        drawRect(Brush.horizontalGradient(g + Color.White, 0f, s.width), size = Size(s.width, s.height / 2))
        drawRect(
            Brush.horizontalGradient(g + Color.Black, 0f, s.width),
            Offset(0f, s.height / 2), Size(s.width, s.height / 2),
        )
    }

    /** Black up to the value, then white with a gray diagonal hatch, split by a hard line. */
    val Threshold = SliderTrack(dim = false) { s, t, _, _ ->
        val x = t * s.width
        drawRect(Color.Black, size = Size(x, s.height))
        drawRect(Color.White, Offset(x, 0f), Size(s.width - x, s.height))
        clipRect(left = x) {
            val step = 7f * density
            var d = -s.height
            while (d < s.width) {
                drawLine(Color(0xFFB0B0B0), Offset(d, s.height), Offset(d + s.height, 0f), 1.6f * density)
                d += step
            }
        }
        drawLine(Color(0xFF808080), Offset(x, 0f), Offset(x, s.height), 1.5f * density)
    }

    /** A dark line that gets softer (blurrier) to the right. */
    val Softness = SliderTrack { s, _, _, _ ->
        drawRect(Color(0xFFF2F2F2), size = s)
        val cy = s.height / 2
        val n = 48
        for (i in 0 until n) {
            val x0 = s.width * i / n; val x1 = s.width * (i + 1) / n
            val soft = i / (n - 1f)
            for (k in 0 until 6) {
                val w = (2.5f + soft * 14f * (k + 1) / 6f) * density
                drawLine(Color.Black.copy(alpha = 0.85f / (1f + soft * 5f)), Offset(x0, cy), Offset(x1 + 0.5f, cy), w)
            }
        }
    }

    /** A jagged line that becomes smooth to the right. */
    val Smoothing = SliderTrack { s, _, _, _ ->
        drawRect(Color(0xFFF2F2F2), size = s)
        val p = Path()
        val cy = s.height / 2
        var x = 0f
        val step = 3f * density
        var up = true
        p.moveTo(0f, cy)
        while (x <= s.width) {
            val f = 1f - x / s.width
            val jag = (if (up) 1f else -1f) * f * s.height * 0.32f
            val wave = sin(x / s.width * 4 * PI).toFloat() * s.height * 0.12f * (1f - f)
            p.lineTo(x, cy + jag + wave)
            up = !up
            x += step
        }
        drawPath(p, Color(0xFF303030), style = Stroke(1.8f * density))
    }

    /** Checkerboard (alpha) under a transparent -> black gradient. */
    val Overlay = SliderTrack { s, _, _, _ ->
        drawChecker(s)
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, s.width), size = s)
    }

    /** White paper -> light gray: more tolerance counts grayer areas as paper. */
    val Tolerance = gradient(0xFFFFFFFF, 0xFFBDBDBD)

    /** A dashed line whose gaps close to the right. */
    val Gaps = SliderTrack { s, _, _, _ ->
        drawRect(Color(0xFFF2F2F2), size = s)
        val cy = s.height / 2
        var x = 0f
        while (x < s.width) {
            val f = 1f - x / s.width
            val dash = 6f * density
            val gap = f * 8f * density
            drawLine(Color(0xFF303030), Offset(x, cy), Offset(minOf(x + dash, s.width), cy), 3f * density)
            x += dash + gap + 0.01f
        }
    }

    /** Scattered dots that thin out to the right. */
    val Specks = SliderTrack { s, _, _, _ ->
        drawRect(Color(0xFFF2F2F2), size = s)
        var seed = 7
        for (i in 0 until 90) {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val fx = (seed % 1000) / 1000f
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val fy = (seed % 1000) / 1000f
            if (fx > 0.15f + (seed % 100) / 100f) continue // fewer to the right
            drawCircle(Color(0xFF404040), 1.1f * density, Offset(fx * s.width, fy * s.height))
        }
    }

    /** A wedge that gets thicker to the right (widths, sizes). */
    val Width = SliderTrack { s, _, _, accent ->
        drawRect(accent.copy(alpha = 0.10f), size = s)
        val p = Path().apply {
            moveTo(0f, s.height / 2); lineTo(s.width, s.height * 0.12f)
            lineTo(s.width, s.height * 0.88f); close()
        }
        drawPath(p, accent.copy(alpha = 0.55f))
    }

    /** Bright glare blobs that fade out to the right. */
    val Glare = SliderTrack { s, _, _, _ ->
        drawRect(Color(0xFF6E6E6E), size = s)
        for (i in 0 until 7) {
            val fx = (i + 0.5f) / 7f
            val a = (1f - fx) * 0.95f
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = a), Color.Transparent), Offset(fx * s.width, s.height / 2), s.height * 0.6f),
                s.height * 0.6f, Offset(fx * s.width, s.height / 2),
            )
        }
    }

    private fun DrawScope.drawChecker(s: Size) {
        val c = 5f * density
        drawRect(Color.White, size = s)
        var y = 0; var py = 0f
        while (py < s.height) {
            var x = 0; var px = 0f
            while (px < s.width) {
                if ((x + y) % 2 == 0) drawRect(Color(0xFFC8C8C8), Offset(px, py), Size(c, c))
                px += c; x++
            }
            py += c; y++
        }
    }
}

/**
 * What a slider controls, shown as a light tint of its row (and of the fill of plain tracks):
 * [tint] = the hue, [bg] = its strength on the row background, [mix] = how far a plain track's
 * fill moves from the theme accent toward the hue.
 */
enum class SliderKind(val tint: Color?, val bg: Float, val mix: Float) {
    /** Strength-like values: amount, intensity, gain. */
    STRENGTH(Color(0xFFE5534B), 0.07f, 0.45f),
    /** Position, rotation and scale: a stronger blue. */
    TRANSFORM(Color(0xFF3D7BF5), 0.12f, 0.7f),
    /** Blending: opacity, mix. */
    BLEND(Color(0xFFA463F2), 0.08f, 0.5f),
    /** Time: speed, durations, delays, offsets in the loop. */
    TIME(Color(0xFFE0B21F), 0.08f, 0.5f),
    /** Everything else: the theme's own colors. */
    GENERAL(null, 0f, 0f),
}

private fun kw(vararg w: String) = Regex("\\b(" + w.joinToString("|") + ")", RegexOption.IGNORE_CASE)
private val TIME_WORDS = kw(
    "speed", "time", "timing", "delay", "hold", "pause", "frames?(?! [xy]\b)", "frame rate", "fps", "duration", "tempo",
    "repeats", "cycles?", "loop", "ease", "fade in", "fade out", "fade length", "flash length", "life",
    "slow", "still time", "starts at", "ends at", "letter delay", "playback",
)
private val BLEND_WORDS = kw("opacity", "blend", "mix", "see-through", "alpha", "transparen", "fade$")
private val TRANSFORM_WORDS = kw(
    "x$", "y$", "anchor", "pan", "panning", "position", "offset", "shift", "distance", "drift", "reach",
    "rotation", "rotate", "angle", "turn", "tilt", "spin", "roll", "skew", "direction", "twist", "orbit",
    "scale", "zoom", "size", "grow", "squash", "squeeze", "stretch", "handle", "move", "frame [xy]",
)
private val STRENGTH_WORDS = kw(
    "strength", "str$", "intensity", "amount", "gain", "factor", "power", "boost", "force", "stiffness",
    "spring", "weight", "influence", "darkness", "strong", "shake", "wobble", "jitter",
)

/** Guesses a slider's [SliderKind] from its label (and value format: ° = rotation, "loop"/s = time). */
fun sliderKindOf(label: String, format: String = ""): SliderKind {
    val l = label.trim()
    return when {
        TIME_WORDS.containsMatchIn(l) || format.contains("loop") || Regex("%[.0-9]*f ?s$").containsMatchIn(format) -> SliderKind.TIME
        BLEND_WORDS.containsMatchIn(l) -> SliderKind.BLEND
        format.contains("°") || TRANSFORM_WORDS.containsMatchIn(l) -> SliderKind.TRANSFORM
        STRENGTH_WORDS.containsMatchIn(l) -> SliderKind.STRENGTH
        else -> SliderKind.GENERAL
    }
}

/** Sliders reset with a double tap on the track instead of a reset button (app setting). */
val LocalDoubleTapReset = compositionLocalOf { false }

/**
 * Property panel host: values with a property path open the copy / paste / link popup when
 * their value is tapped, and show a link mark while another value drives them.
 */
interface PropHost {
    fun linked(path: String): Boolean
    /** The large menu of the value at [path]: its property panel (what holding a setting opens). */
    fun open(path: String)
    /** Its small menu, over the spot [at] of the window (what a tap opens). */
    fun small(path: String, at: androidx.compose.ui.unit.IntRect) = open(path)
    /** True when [path] is pinned (Globals tab): marked with 📌. */
    fun input(path: String): Boolean = false
    /** True when [path] is driven over time by a curve: marked with ∿. */
    fun driven(path: String): Boolean = false
    /** What its curve (or random values) makes of the value at [path] right now; null = nothing does. Follows the playhead. */
    fun output(path: String): com.subspace.stickerlab.data.Drivers.Output? = null
    /** Opens the rotation panel (dial, snapping, steps) for the angle at [path]. */
    fun rotate(path: String) {}
    /** The slider's own range for [path] (property panel › Range); null = the value's usual range. */
    fun range(path: String): ClosedFloatingPointRange<Float>? = null
    /** The slider of [path] slides freely (property panel › Free): marked with ⇢. */
    fun free(path: String): Boolean = false
    /** The slider of [path] goes in multiples of this (property panel › Snap). */
    fun step(path: String): Float? = null
    /** What more shows with the slider of [path] in the menus (property panel › the boxes' yellow icons); null = only the slider. */
    fun extras(path: String): MenuExtras? = null
    /** What can be copied, pasted and linked at [path] right now; null = nothing. */
    fun clip(path: String): ValueClip? = null
}

/** Copying, pasting and linking one value: [pasted] is what was copied last (null = nothing yet), [link] null = it can't be linked to that; [unlink] set = it follows another value now. */
class ValueClip(val pasted: String?, val copy: () -> Unit, val paste: () -> Unit, val link: (() -> Unit)?, val unlink: (() -> Unit)?)

/** Copy, Paste and Link for the value at [path], in the menus that open over it; [onDone]: something else is set there now. */
@Composable
internal fun ClipRow(path: String?, modifier: Modifier = Modifier, onDone: () -> Unit) {
    val clip = path?.let { LocalPropHost.current?.clip(it) } ?: return
    val c = MaterialTheme.colorScheme
    @Composable
    fun androidx.compose.foundation.layout.RowScope.one(icon: ImageVector, text: String, says: String, on: Boolean, tint: Color, act: () -> Unit) = Row(
        Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(10.dp)).background(c.surfaceContainerHighest).clickable(enabled = on, onClickLabel = says, onClick = act)
            .semantics(mergeDescendants = true) { contentDescription = says }.alpha(if (on) 1f else 0.38f).padding(horizontal = 6.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = tint)
        Text(text, Modifier.padding(start = 5.dp), fontSize = 12.sp, maxLines = 1, softWrap = false, color = c.onSurface)
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(5.dp)) {
        one(androidx.compose.material.icons.Icons.Filled.ContentCopy, "Copy", "Copy this value", true, CLIP_TINT) { clip.copy() }
        one(androidx.compose.material.icons.Icons.Filled.ContentPaste, "Paste", "Paste" + (clip.pasted?.let { " $it" } ?: ""), clip.pasted != null, CLIP_TINT) { clip.paste(); onDone() }
        if (clip.unlink != null) one(androidx.compose.material.icons.Icons.Filled.LinkOff, "Unlink", "Unlink: a value of its own again", true, CLIP_LINK) { clip.unlink.invoke(); onDone() }
        else one(androidx.compose.material.icons.Icons.Filled.Link, "Link", "Link to the copied value: follows it", clip.link != null, CLIP_LINK) { clip.link?.invoke(); onDone() }
    }
}

private val CLIP_TINT = Color(0xFF60A5FA)
private val CLIP_LINK = Color(0xFF5CC07C)

/** In the menus: whether the value has its [slider] there, and the [rows] under it. */
class MenuExtras(val slider: Boolean, val rows: (@Composable () -> Unit)?)

/** [onChange] of a slider's drag, in the steps set for the value at [path], if any. */
@Composable
private fun inSteps(path: String?, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit): (Float) -> Unit {
    val step = path?.let { LocalPropHost.current?.step(it) } ?: return onChange
    return { v -> onChange(com.subspace.stickerlab.data.Steps.fit(v, step, false, range.start, range.endInclusive)) }
}

val LocalPropHost = compositionLocalOf<PropHost?> { null }

/** [value] as [text] says it; with a curve what that makes of it now: in its place, or in brackets when it is the value times the curve. */
@Composable
internal fun withOutput(path: String?, value: Float, text: (Float) -> String): String {
    val o = path?.let { LocalPropHost.current?.output(it) } ?: return text(value)
    return if (o.times) text(value) + " (" + text(o.value) + ")" else text(o.value)
}

/** The range set for the value at [path] (property panel › Range); null = its usual one. */
@Composable
private fun setRange(path: String?): ClosedFloatingPointRange<Float>? = path?.let { LocalPropHost.current?.range(it) }

/**
 * One parameter as a slider: a single bar with icon, label and value in it ([SliderLook.compact]), or
 * those over the track. Dragging moves the value on from where it is, by the finger's way.
 * [onChange] fires continuously while dragging; [onCommit] once when the gesture ends
 * (used for the undo history).
 * With [onToggle], tapping icon + label switches the effect on/off ([enabled]); while off the
 * slider is grayed out, and dragging it switches the effect back on.
 * With [onMark], tapping icon + label marks this slider ([marked]: shown with a lock), e.g. as
 * the value that stays put while related ones change.
 */
@Composable
fun CompactSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    default: Float,
    onChange: (Float) -> Unit,
    onCommit: () -> Unit,
    format: String = "%.2f",
    /** null = one fitting the label. */
    icon: ImageVector? = null,
    track: SliderTrack = Tracks.Plain,
    enabled: Boolean = true,
    onToggle: ((Boolean) -> Unit)? = null,
    /** Shown instead of [format] (e.g. an index slider showing the value it picks). */
    valueText: ((Float) -> String)? = null,
    /** Property path: tapping the value opens the copy / paste / link popup. */
    propPath: String? = null,
    marked: Boolean = false,
    onMark: (() -> Unit)? = null,
    /** Tint category; null = guessed from [label] and [format] ([sliderKindOf]). */
    kind: SliderKind? = null,
    /** Slides freely ([slideBy]), past [range] too; else as the property panel says for [propPath] (then within it). */
    free: Boolean = false,
    /** Whole numbers only: the track's curve is drawn in steps ([SliderTrack.whole]). */
    whole: Boolean = false,
    /** The color of its bar and picture, as of what the value belongs to; null = its [kind]'s. */
    tint: Color? = null,
    /** Runs over the range set for [propPath] (property panel › Range), when there is one. */
    ownRange: Boolean = true,
) {
    val range = (if (ownRange) setRange(propPath) else null) ?: range
    // more of its settings with it: they take the whole width, not half of a row
    val extra = propPath?.let { LocalPropHost.current?.extras(it) }
    if (extra == null) { SliderBar(label, value, range, default, onChange, onCommit, format, icon, track, enabled, onToggle, valueText, propPath, marked, onMark, kind, free, whole, tint); return }
    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth(), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(3.dp)) {
        if (extra.slider) SliderBar(label, value, range, default, onChange, onCommit, format, icon, track, enabled, onToggle, valueText, propPath, marked, onMark, kind, free, whole, tint, extended = true)
        else {
            // its slider is not wanted here: its name and value, still the way to its panel
            Row(Modifier.fillMaxWidth().height(24.dp).clip(RoundedCornerShape(8.dp)).propTap(propPath).padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon ?: remember(label) { com.subspace.stickerlab.ui.editor.paramIcon("", label) }, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(label, Modifier.padding(start = 4.dp).weight(1f), fontSize = 11.sp, maxLines = 1, fontWeight = FontWeight.Medium)
                Text(withOutput(propPath, value) { valueText?.invoke(it) ?: format.format(it) }, fontSize = 12.sp, maxLines = 1, color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
            }
        }
        extra.rows?.invoke()
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SliderBar(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    default: Float,
    onChange: (Float) -> Unit,
    onCommit: () -> Unit,
    format: String,
    icon: ImageVector?,
    track: SliderTrack,
    enabled: Boolean,
    onToggle: ((Boolean) -> Unit)?,
    valueText: ((Float) -> String)?,
    propPath: String?,
    marked: Boolean,
    onMark: (() -> Unit)?,
    kind: SliderKind?,
    free: Boolean,
    whole: Boolean,
    tint: Color?,
    /** More of its settings stand under it: it stays a bar over the whole width. */
    extended: Boolean = false,
) {
    val drag = inSteps(propPath, range, onChange)
    val track = remember(track, whole, range) { if (whole) track.whole(range) else track }
    val sk = kind ?: remember(label, format) { sliderKindOf(label, format) }
    val hue = tint ?: sk.tint
    val mix = if (tint != null) 1f else sk.mix
    val wash = if (tint != null) 0.12f else sk.bg
    val image = icon ?: remember(label) { com.subspace.stickerlab.ui.editor.paramIcon("", label) }
    val doubleTap = LocalDoubleTapReset.current
    val host = LocalPropHost.current
    val linked = propPath != null && host?.linked(propPath) == true
    val isInput = propPath != null && host?.input(propPath) == true
    val isDriven = propPath != null && host?.driven(propPath) == true
    val slides = free || propPath != null && host?.free(propPath) == true
    val dim = if (enabled) 1f else 0.38f
    val reset = { onChange(default); onCommit() }
    val resetNow by rememberUpdatedState(reset)
    val shape = RoundedCornerShape(10.dp)
    val changed = value != default
    // tap = the small menu, hold = the property panel
    var small by remember { mutableStateOf(false) }
    val onValue = { small = true }
    // (no panel of its own: the small menu, large)
    var big by remember { mutableStateOf(false) }
    val onLarge = { if (propPath != null && host != null) host.open(propPath) else { big = true; small = true } }
    val menu: @Composable () -> Unit = {
        if (small) ValuePopup(
            label, value, range, default, { valueText?.invoke(it) ?: format.format(it) }, if (valueText != null) "" else format, propPath, { v -> if (!enabled) onToggle?.invoke(true); drag(v) }, onCommit, whole, !free, large = big,
        ) { small = false; big = false }
    }
    val valueColor = when {
        value < range.start - 1e-4f || value > range.endInclusive + 1e-4f -> MaterialTheme.colorScheme.error
        linked -> MaterialTheme.colorScheme.tertiary
        changed -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val squeezed = LocalSqueezed.current
    if (LocalBubbles.current && !squeezed && enabled && onToggle == null && onMark == null && !extended) {
        val c = MaterialTheme.colorScheme
        val picFormat = if (valueText != null) "" else format
        val down = LocalFromTop.current
        val pic = remember(label, picFormat, whole, down) { boxPic(label, picFormat, whole, range.start < 0f).let { if (down && it == BubblePic.HEIGHT) BubblePic.AT_HEIGHT else it } }
        BubbleSlider(
            label, value, range, default, drag, onCommit, { valueText?.invoke(it) ?: format.format(it) }, if (valueText != null) "" else format,
            tint ?: BoxKind.of(pic, label).color,
            propPath, slides, !free, whole, Modifier.bubble(), pic,
        )
        return
    }
    if (SliderLook.compact || squeezed) {
        val c = MaterialTheme.colorScheme
        val accent = hue?.let { androidx.compose.ui.graphics.lerp(c.primary, it, mix) } ?: c.primary
        val span = range.endInclusive - range.start
        val t = if (span > 0f) ((value - range.start) / span).coerceIn(0f, 1f) else 0f
        val zeroT = if (range.start < 0f && range.endInclusive > 0f) -range.start / span else 0f
        // the name and value stand at the top, partly on the track's picture: with a halo
        val halo = androidx.compose.material3.LocalTextStyle.current.copy(shadow = androidx.compose.ui.graphics.Shadow(c.surface, androidx.compose.ui.geometry.Offset.Zero, 4f))
        Row(
            Modifier.packable().fillMaxWidth().padding(vertical = if (squeezed) 0.dp else 1.dp).height(if (squeezed) 26.dp else 28.dp).clip(shape)
                .background(c.surfaceVariant.copy(alpha = 0.45f))
                .then(if (hue != null) Modifier.background(hue.copy(alpha = wash)) else Modifier)
                .drawBehind {
                    drawSliderBar(track, t, zeroT, accent, c.surface, c.outline, handle = enabled)
                    // off: faded
                    if (!enabled) drawRect(c.surface.copy(alpha = 0.6f))
                }
                .border(1.dp, hue?.let { androidx.compose.ui.graphics.lerp(c.outlineVariant, it, 0.35f) } ?: c.outlineVariant.copy(alpha = 0.6f), shape)
                .pointerInput(doubleTap) { if (doubleTap) detectTapGestures(onDoubleTap = { resetNow() }) }
                .slideBy(value, range, { v -> if (!enabled) onToggle?.invoke(true); drag(v) }, onCommit, slides, limited = !free),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // the name (a button where it switches or marks something)
            Row(
                Modifier.weight(1f).fillMaxHeight()
                    .combinedClickable(onDoubleClick = if (doubleTap) resetNow else null, onLongClick = onLarge) { if (onToggle != null) onToggle(!enabled) else if (onMark != null) onMark() else onValue() }
                    .padding(start = 7.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(image, null, Modifier.size(14.dp), tint = if (marked || (onToggle != null && enabled)) c.primary else c.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.45f))
                Spacer(Modifier.width(4.dp))
                Text(
                    label + (if (isDriven) " ∿" else "") + (if (isInput) " 📌" else "") + if (slides) " ⇢" else "", fontSize = 11.sp, lineHeight = 12.sp, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, fontWeight = FontWeight.Medium,
                    color = if (marked) c.primary else c.onSurface.copy(alpha = if (enabled) 1f else 0.45f),
                    textDecoration = if (enabled) null else TextDecoration.LineThrough, modifier = Modifier.weight(1f, fill = false), style = halo,
                )
                if (marked) Icon(Icons.Filled.Lock, "Stays put", Modifier.padding(start = 3.dp).size(11.dp), tint = c.primary)
                if (linked) Icon(Icons.Filled.Link, "Linked", Modifier.padding(start = 3.dp).size(12.dp), tint = c.tertiary)
            }
            if (!doubleTap && changed) Icon(
                Icons.Filled.RestartAlt, "Reset $label",
                Modifier.padding(bottom = 8.dp).size(20.dp).clip(RoundedCornerShape(11.dp)).clickable { reset() }.padding(4.dp), tint = c.onSurfaceVariant,
            )
            // the value takes taps over the bar's whole height
            Box(
                Modifier.fillMaxHeight().combinedClickable(onClick = onValue, onLongClick = onLarge).padding(start = 8.dp, end = 7.dp, bottom = 9.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                menu()
                Text(
                    withOutput(propPath, value) { valueText?.invoke(it) ?: format.format(it) }, fontSize = 12.sp, lineHeight = 13.sp, maxLines = 1, fontWeight = FontWeight.Medium,
                    color = valueColor, textDecoration = if (propPath != null && host != null) TextDecoration.Underline else null, modifier = Modifier.alpha(dim), style = halo,
                )
            }
        }
    } else
    // one rounded box: [title + icons ... value] over the slider, full width
    androidx.compose.foundation.layout.Column(
        Modifier.packable().fillMaxWidth().padding(vertical = 2.dp).clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .then(if (hue != null) Modifier.background(hue.copy(alpha = wash)) else Modifier)
            .border(
                1.dp,
                hue?.let { androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.outlineVariant, it, 0.35f) }
                    ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                shape,
            ),
    ) {
        run {
            val labelMod = when {
                onToggle != null -> Modifier.clip(RoundedCornerShape(6.dp)).combinedClickable(onLongClick = onLarge) { onToggle(!enabled) }
                onMark != null -> Modifier.clip(RoundedCornerShape(6.dp)).combinedClickable(onLongClick = onLarge) { onMark() }
                else -> Modifier.clip(RoundedCornerShape(6.dp)).combinedClickable(onLongClick = onLarge, onClick = onValue)
            }
            // title row: icon + label on the left, state icons right after the title
            Row(Modifier.fillMaxWidth().height(16.dp).padding(start = 6.dp, end = 6.dp, top = 3.dp).then(labelMod), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    val tint = when {
                        marked -> MaterialTheme.colorScheme.primary
                        onToggle == null -> MaterialTheme.colorScheme.onSurfaceVariant
                        enabled -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    }
                    Icon(icon, null, Modifier.size(11.dp), tint = tint)
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    label + (if (isDriven) " ∿" else "") + (if (isInput) " 📌" else "") + if (slides) " ⇢" else "", fontSize = 10.sp, lineHeight = 11.sp, maxLines = 1,
                    color = if (marked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.45f),
                    textDecoration = if (enabled) null else TextDecoration.LineThrough,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (marked) {
                    Spacer(Modifier.width(3.dp))
                    Icon(Icons.Filled.Lock, "Stays put", Modifier.size(10.dp), tint = MaterialTheme.colorScheme.primary)
                }
                if (linked) {
                    Spacer(Modifier.width(3.dp))
                    Icon(Icons.Filled.Link, "Linked", Modifier.size(11.dp), tint = MaterialTheme.colorScheme.tertiary)
                }
                if (!doubleTap && changed) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Filled.RestartAlt, "Reset $label",
                        Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).clickable { reset() },
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // the value: far right of the title row
                Spacer(Modifier.weight(1f))
                val valueMod = Modifier.clip(RoundedCornerShape(4.dp)).combinedClickable(
                    onClick = onValue,
                    onLongClick = onLarge,
                )
                Box { menu() }
                Text(
                    withOutput(propPath, value) { valueText?.invoke(it) ?: format.format(it) }, fontSize = 11.sp, lineHeight = 12.sp, textAlign = TextAlign.End, maxLines = 1,
                    modifier = valueMod.alpha(dim).padding(start = 6.dp),
                    color = valueColor,
                    textDecoration = if (propPath != null && host != null) TextDecoration.Underline else null,
                )
            }
            FillSlider(
                value, range,
                { v -> if (!enabled) onToggle?.invoke(true); drag(v) },
                onCommit, track, Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 3.dp, bottom = 1.dp).height(28.dp).alpha(dim),
                onDoubleTap = if (doubleTap) reset else null, onHold = onLarge,
                trackDp = 14f, relative = true, free = slides, limited = !free,
                fillColor = hue?.let { androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.primary, it, mix) },
            )
        }
    }
}

/**
 * A small slider beside a title: [icon] (null = none: the bar starts at the edge) and a bar as high as a blend mode's button ([THIN_BUTTON]) with
 * the value in it, in a row as big as [modifier] makes it, all of it dragged like [CompactSlider]. A tap opens its small menu, holding it the property panel of [propPath] (none: the menu, large), a double
 * tap resets it (with that setting on).
 */
@Composable
fun MiniSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>, default: Float, onChange: (Float) -> Unit, onCommit: () -> Unit,
    icon: ImageVector?, valueText: (Float) -> String, propPath: String? = null, modifier: Modifier = Modifier, track: SliderTrack = Tracks.Plain,
) {
    val host = LocalPropHost.current
    val range = setRange(propPath) ?: range
    val c = MaterialTheme.colorScheme
    var small by remember { mutableStateOf(false) }
    var big by remember { mutableStateOf(false) }
    val hold by rememberUpdatedState({ if (propPath != null && host != null) host.open(propPath) else { big = true; small = true } })
    val reset by rememberUpdatedState({ onChange(default); onCommit() })
    val doubleTap = LocalDoubleTapReset.current
    val span = range.endInclusive - range.start
    val t = if (span > 0f) ((value - range.start) / span).coerceIn(0f, 1f) else 0f
    Row(
        modifier
            .pointerInput(doubleTap) { detectTapGestures(onTap = { small = true }, onLongPress = { hold() }, onDoubleTap = if (doubleTap) ({ reset() }) else null) }
            .slideBy(value, range, inSteps(propPath, range, onChange), onCommit, propPath != null && host?.free(propPath) == true),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, label, Modifier.size(11.dp), tint = c.onSurfaceVariant)
        Box(
            Modifier.weight(1f).padding(start = if (icon != null) 3.dp else 0.dp).height(THIN_BUTTON).clip(RoundedCornerShape(5.dp)).background(c.surfaceVariant)
                .drawBehind { drawSliderBar(track, t, 0f, c.primary, c.surface, c.outline, text = false) },
            contentAlignment = Alignment.Center,
        ) {
            if (small) ValuePopup(label, value, range, default, valueText, "", propPath, onChange, onCommit, large = big) { small = false; big = false }
            val linked = propPath != null && host?.linked(propPath) == true
            // (on the track's picture and the handle: with a dark or light edge around it)
            Text(
                withOutput(propPath, value, valueText) + if (propPath != null && host?.driven(propPath) == true) " ∿" else "", maxLines = 1, softWrap = false,
                color = if (linked) c.tertiary else c.onSurface,
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.SemiBold,
                    platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                    shadow = androidx.compose.ui.graphics.Shadow(c.surface, Offset.Zero, 5f),
                ),
            )
        }
    }
}

/**
 * Types a number for [label] (now [value]): the keyboard opens at once, the text selected; OK or
 * the keyboard's Done gives it ([onDone] null = cancelled).
 */
@Composable
fun NumberEntryDialog(label: String, value: Float, recommended: ClosedFloatingPointRange<Float>? = null, propPath: String? = null, onDone: (Float?) -> Unit) {
    val start = remember { if (value == Math.round(value).toFloat()) Math.round(value).toString() else "%.4f".format(java.util.Locale.ROOT, value).trimEnd('0').trimEnd('.') }
    var text by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(start, androidx.compose.ui.text.TextRange(0, start.length))) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val done = { onDone(text.text.replace(',', '.').toFloatOrNull()) }
    androidx.compose.ui.window.Dialog(onDismissRequest = { onDone(null) }) {
        androidx.compose.material3.Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp) {
            androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) {
                Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                androidx.compose.material3.OutlinedTextField(
                    text, { text = it }, singleLine = true,
                    modifier = Modifier.padding(vertical = 8.dp).focusRequester(focus),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                        imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                    ),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { done() }),
                )
                // any number goes; outside the usual range it only warns (as the property panel does)
                if (recommended != null) {
                    val typed = text.text.replace(',', '.').toFloatOrNull()
                    val out = typed != null && (typed < recommended.start || typed > recommended.endInclusive)
                    fun f(v: Float) = if (v == Math.round(v).toFloat()) Math.round(v).toString() else "%.2f".format(java.util.Locale.ROOT, v)
                    Text(
                        "Recommended: " + f(recommended.start) + " … " + f(recommended.endInclusive) + if (out) " · past the recommended range" else "",
                        fontSize = 11.sp, color = if (out) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ClipRow(propPath, Modifier.padding(top = 10.dp)) { onDone(null) }
                Row(Modifier.fillMaxWidth()) {
                    val host = LocalPropHost.current
                    if (propPath != null && host != null) androidx.compose.material3.TextButton(onClick = { onDone(null); host.open(propPath) }) { Text("Properties") }
                    Spacer(Modifier.weight(1f))
                    androidx.compose.material3.TextButton(onClick = { onDone(null) }) { Text("Cancel") }
                    androidx.compose.material3.TextButton(onClick = { done() }) { Text("OK") }
                }
            }
        }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) { focus.requestFocus() }
}

/** Header of a group of effects with a switch that turns the whole group on or off. */
@Composable
fun CategoryHeader(label: String, icon: ImageVector, on: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(8.dp)).clickable { onToggle(!on) }
            .padding(start = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon, null, Modifier.size(18.dp),
            tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            if (on) "$label effects on" else "$label effects off",
            Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (on) 1f else 0.55f),
        )
        Switch(on, onToggle, Modifier.scale(0.7f))
    }
}

/** Fill slider: illustrated track, the part from neutral to the value highlighted, a slim bar as the handle. */
@Composable
fun FillSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onCommit: () -> Unit,
    track: SliderTrack,
    modifier: Modifier = Modifier,
    onDoubleTap: (() -> Unit)? = null,
    /** The finger rests on it. */
    onHold: (() -> Unit)? = null,
    /** Height of the illustrated track (dp); the handle bar sticks out a little above and below. */
    trackDp: Float = 20f,
    /** Fill color of plain tracks; null = the theme accent. */
    fillColor: Color? = null,
    /** Dragging moves the value on from where it is ([slideBy]); off: to the finger. */
    relative: Boolean = false,
    /** [relative]: slides freely ([slideBy]). */
    free: Boolean = false, limited: Boolean = true,
) {
    val doubleTap by rememberUpdatedState(onDoubleTap)
    val hold by rememberUpdatedState(onHold)
    var widthPx by remember { mutableIntStateOf(1) }
    val change by rememberUpdatedState(onChange)
    val commit by rememberUpdatedState(onCommit)
    val span = range.endInclusive - range.start
    fun valueAt(x: Float): Float {
        val t = (x / widthPx).coerceIn(0f, 1f)
        return range.start + t * span
    }
    val accent = fillColor ?: MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outline
    val dimColor = MaterialTheme.colorScheme.surface
    Box(
        modifier
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(range, onDoubleTap != null, onHold != null) {
                val held: ((Offset) -> Unit)? = if (onHold != null) ({ hold?.invoke() }) else null
                if (onDoubleTap != null) {
                    detectTapGestures(
                        onDoubleTap = { doubleTap?.invoke() }, onLongPress = held,
                        onTap = { change(valueAt(it.x)); commit() },
                    )
                } else {
                    detectTapGestures(onLongPress = held) { change(valueAt(it.x)); commit() }
                }
            }
            .then(
                if (relative) Modifier.slideBy(value, range, onChange, onCommit, free, limited) else Modifier.pointerInput(range) {
                    detectSliderDrags(onStart = { change(valueAt(it.x)) }, onEnd = { commit() }) { ch, _ -> change(valueAt(ch.position.x)) }
                },
            ),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val h = trackDp * density
            val top = (size.height - h) / 2
            val w = size.width
            val r = CornerRadius(6f * density)
            val t = ((value - range.start) / span).coerceIn(0f, 1f)
            // Bipolar ranges (e.g. -1..1) fill from zero, others from the start.
            val zeroT = if (range.start < 0f && range.endInclusive > 0f) (-range.start / span) else 0f
            val shape = Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, top, w, top + h, r))
            }
            clipPath(shape) {
                translate(0f, top) {
                    track.paint(this, Size(w, h), t, zeroT, accent)
                    if (track.dim) {
                        val a = minOf(t, zeroT) * w; val b = maxOf(t, zeroT) * w
                        drawRect(dimColor.copy(alpha = 0.55f), size = Size(a, h))
                        drawRect(dimColor.copy(alpha = 0.55f), Offset(b, 0f), Size(w - b, h))
                    }
                }
            }
            drawRoundRect(outline.copy(alpha = 0.6f), Offset(0f, top), Size(w, h), r, style = Stroke(1f * density))
            // neutral mark for bipolar sliders
            if (zeroT > 0f) {
                val zx = zeroT * w
                drawLine(outline.copy(alpha = 0.7f), Offset(zx, top + h - 4f * density), Offset(zx, top + h), 1f * density)
            }
            // handle: a slim bar, slightly taller than the track
            val x = (t * w).coerceIn(2f * density, w - 2f * density)
            drawLine(Color.Black.copy(alpha = 0.55f), Offset(x, top - 4f * density), Offset(x, top + h + 4f * density), 5f * density, StrokeCap.Round)
            drawLine(Color.White, Offset(x, top - 3f * density), Offset(x, top + h + 3f * density), 2.5f * density, StrokeCap.Round)
        }
    }
}

/** A switch that a tap turns; held, the property panel of [path] opens. */
@Composable
internal fun Modifier.switchTap(on: Boolean, path: String?, onChange: (Boolean) -> Unit): Modifier {
    val host = LocalPropHost.current
    if (path == null || host == null) return toggleable(value = on, role = Role.Switch, onValueChange = onChange)
    return combinedClickable(role = Role.Switch, onLongClickLabel = "Property panel", onLongClick = { host.open(path) }) { onChange(!on) }.semantics { toggleableState = androidx.compose.ui.state.ToggleableState(on) }
}

@Composable
fun CompactToggle(label: String, value: Boolean, icon: ImageVector? = null, title: String? = null, propPath: String? = null, onChange: (Boolean) -> Unit) {
    if (LocalBubbles.current && title == null) return SideToggle(label, value, icon ?: remember(label) { com.subspace.stickerlab.ui.editor.paramIcon("", label) }, propPath, onChange)
    // the whole row is a button (tap anywhere), the switch on the right shows the state
    val shape = RoundedCornerShape(10.dp)
    val squeezed = LocalSqueezed.current && title == null
    // with a title: a bold name, the description below it (the row grows to fit)
    val size = if (squeezed) Modifier.height(26.dp) else if (title == null) Modifier.height(38.dp) else Modifier.heightIn(min = 38.dp).padding(vertical = 5.dp)
    Row(
        (if (squeezed) Modifier.packable().fillMaxWidth() else Modifier.fillMaxWidth().padding(vertical = 2.dp)).clip(shape)
            .background(
                if (value) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            )
            .switchTap(value, propPath, onChange)
            .then(size)
            .padding(start = 10.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
        }
        val fg = if (value) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
        if (title == null) {
            Text(label, Modifier.weight(1f), fontSize = if (squeezed) 11.sp else 12.sp, lineHeight = if (squeezed) 12.sp else 13.sp, maxLines = 2, color = fg)
        } else {
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                Text(title, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = fg)
                if (label.isNotEmpty()) Text(label, fontSize = 11.sp, lineHeight = 13.sp, color = fg.copy(alpha = 0.8f))
            }
        }
        // state only: the row handles the tap
        Switch(value, null, if (squeezed) Modifier.size(width = 34.dp, height = 26.dp).wrapContentSize(unbounded = true).scale(0.55f) else Modifier.scale(0.7f))
    }
}

/** Thin separator between groups of controls. */
@Composable
fun SectionDivider() {
    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}
