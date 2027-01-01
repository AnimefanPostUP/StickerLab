package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AppPrefs
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A color being edited: [original] (restored on cancel), the preset [swatches], and [apply]
 * (`final` = false while adjusting live, true once confirmed or cancelled).
 */
class ColorRequest(
    val title: String,
    val original: Int,
    val swatches: List<Int>,
    /** The property path of the color (for its siblings, see [ColorSibling]); null = not a document color. */
    val path: String? = null,
    /** Its siblings as they are now, for a color without a path (an effect only being tried; changes are live, no undo step). */
    val siblings: (() -> List<ColorSibling>)? = null,
    /** Can be see-through (false: always opaque, e.g. the preview's background). */
    val alpha: Boolean = true,
    val apply: (argb: Int, final: Boolean) -> Unit,
) {
    /** The alpha chosen so far: a color picked from the image keeps it. */
    internal var alphaNow = original ushr 24
    internal fun sampled(c: Int): Int = (c and 0xFFFFFF) or ((if (!alpha || alphaNow == 0) 255 else alphaNow) shl 24)
}

/**
 * Another color of the same thing (an effect's other colors, fill / outline, color 1 / 2…):
 * a bubble in the picker, marked [mark], in its [color] now; tapping it edits that color.
 */
class ColorSibling(val mark: String, val name: String, val color: Int, val selected: Boolean, val open: () -> Unit)

private enum class PickerView(val label: String) { WHEEL("Wheel"), SLIDERS("Sliders") }
private enum class ChannelSet(val label: String) { RGB("RGB"), HSL("HSL"), HSV("HSV") }

/**
 * Color picker as a panel hovering over the bottom of the screen (the image stays visible).
 * A bar switches between the HSV wheel and channel sliders (RGB / HSL / HSV). Every value has a
 * button on the right; tapping it opens the keyboard to type the exact value (the panel moves
 * up above the keyboard). Changes apply live; OK or swiping down keeps them, Cancel (or back) restores the original.
 * [current]: the color to show; a new value (e.g. from the eyedropper) is taken over.
 * [eyedropper] / [onEyedropper]: picking from the image is active / switch it on or off.
 */
@Composable
fun ColorPickerPanel(
    request: ColorRequest,
    current: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    eyedropper: Boolean = false,
    onEyedropper: ((Boolean) -> Unit)? = null,
    /** The other colors of the same thing, as bubbles (shown when there are two or more). */
    siblings: List<ColorSibling> = emptyList(),
) {
    val init = remember(request, current) { FloatArray(3).also { android.graphics.Color.colorToHSV(current, it) } }
    var h by remember(request, current) { mutableStateOf(init[0]) }
    var sat by remember(request, current) { mutableStateOf(init[1]) }
    var v by remember(request, current) { mutableStateOf(init[2]) }
    var color by remember(request, current) { mutableIntStateOf(current) }
    // a color that was "none" (fully see-through) shows as soon as one is picked, unless its alpha was set here
    var alphaSet by remember(request) { mutableStateOf(false) }
    // wheel / sliders and the slider channels are remembered across projects
    val app = AppPrefs.get(LocalContext.current)
    val prefs by app.settings.collectAsState()
    val view = PickerView.entries.getOrElse(prefs.colorPickerView) { PickerView.WHEEL }
    val channels = ChannelSet.entries.getOrElse(prefs.colorPickerChannels) { ChannelSet.RGB }
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val closeDistance = with(LocalDensity.current) { 80.dp.toPx() }

    fun give(rgb: Int, alpha: Int) {
        color = (rgb and 0xFFFFFF) or (alpha shl 24); request.alphaNow = alpha
        request.apply(color, false)
    }
    fun alphaKept() = (color ushr 24).let { if (!request.alpha || (it == 0 && !alphaSet)) 255 else it }
    fun setHsv(nh: Float, ns: Float, nv: Float) {
        h = nh; sat = ns; v = nv
        give(android.graphics.Color.HSVToColor(floatArrayOf(nh, ns, nv)), alphaKept())
    }
    fun setArgb(c: Int, alpha: Int = alphaKept()) {
        val f = FloatArray(3)
        android.graphics.Color.colorToHSV(c, f)
        // keep the hue when the new color is gray (its hue is undefined)
        h = if (f[1] < 1e-3f || f[2] < 1e-3f) h else f[0]
        sat = f[1]; v = f[2]
        give(c, if (request.alpha) alpha else 255)
    }
    fun setAlpha(a: Int) { alphaSet = true; give(color, a.coerceIn(0, 255)) }
    fun cancel() { request.apply(request.original, true); onDismiss() }
    fun confirm() { request.apply(color, true); onDismiss() }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 14.dp,
        modifier = modifier
            .imePadding() // above the keyboard while typing a value
            .fillMaxWidth().padding(8.dp)
            .offset { IntOffset(0, drag.value.roundToInt()) }
            .draggable(
                rememberDraggableState { d -> scope.launch { drag.snapTo((drag.value + d).coerceAtLeast(0f)) } },
                Orientation.Vertical,
                onDragStopped = { if (drag.value > closeDistance) { drag.snapTo(0f); confirm() } else drag.animateTo(0f) }, // swiping away keeps the color
            ),
    ) {
        Column(Modifier.padding(horizontal = 10.dp).padding(bottom = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.fillMaxWidth().padding(top = 5.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(36.dp).height(4.dp).background(MaterialTheme.colorScheme.outline, RoundedCornerShape(2.dp)))
            }
            // the other colors of the same thing (tap one to edit it instead, this one is kept) · cancel / ok
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (siblings.size > 1) {
                    siblings.forEach { sb ->
                        val fill = androidx.compose.ui.graphics.Color(sb.color)
                        val ink = if (fill.luminance() > 0.5f) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White
                        Box(
                            Modifier.size(32.dp).clip(CircleShape).checker(sb.color).background(fill)
                                .border(
                                    if (sb.selected) 3.dp else 1.dp,
                                    if (sb.selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape,
                                )
                                .clickable(enabled = !sb.selected) { sb.open() },
                            contentAlignment = Alignment.Center,
                        ) { Text(sb.mark, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ink) }
                    }
                    Text(
                        siblings.firstOrNull { it.selected }?.name.orEmpty(), Modifier.weight(1f), fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = ::cancel, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Cancel") }
                    TextButton(onClick = ::confirm, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("OK") }
                }
            }
            // title · hex value · old | new · wheel / sliders · channels · eyedropper
            // (the color's own name is next to the bubbles, not repeated in the title)
            val picked = siblings.firstOrNull { it.selected }?.name
            val title = if (siblings.size > 1 && picked != null) {
                request.title.removeSuffix(picked).trimEnd().removeSuffix("›").removeSuffix("·").trimEnd().ifEmpty { "Color" }
            } else request.title
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    title, Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    maxLines = 2, lineHeight = 15.sp, overflow = TextOverflow.Ellipsis,
                )
                val solid = !request.alpha || color ushr 24 == 255
                ValueButton(if (solid) "#%06X".format(color and 0xFFFFFF) else "#%08X".format(color), KeyboardType.Ascii, width = if (solid) 78 else 90) { t ->
                    // (eight digits: alpha first)
                    parseHex(t)?.let { if (t.trim().removePrefix("#").length == 8) { alphaSet = true; setArgb(it, it ushr 24) } else setArgb(it) }
                }
                NewOld(color, request.original) { setArgb(request.original, request.original ushr 24) }
                val other = if (view == PickerView.WHEEL) PickerView.SLIDERS else PickerView.WHEEL
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer)
                        .clickable { app.update { it.copy(colorPickerView = other.ordinal) } },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (view == PickerView.WHEEL) Icons.Filled.DonutLarge else Icons.Filled.Tune,
                        "${view.label} (tap for ${other.label})", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (view == PickerView.SLIDERS) {
                    var open by remember { mutableStateOf(false) }
                    Box {
                        Row(
                            Modifier.height(34.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.secondaryContainer)
                                .clickable { open = true }.padding(start = 8.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(channels.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                        DropdownMenu(open, { open = false }) {
                            ChannelSet.entries.forEach { cs ->
                                DropdownMenuItem(
                                    text = { Text(cs.label, fontWeight = if (cs == channels) FontWeight.Bold else null) },
                                    onClick = { open = false; app.update { it.copy(colorPickerChannels = cs.ordinal) } },
                                )
                            }
                        }
                    }
                }
                if (onEyedropper != null) {
                    FilledTonalIconToggleButton(checked = eyedropper, onCheckedChange = onEyedropper, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Filled.Colorize, "Pick from image", Modifier.size(18.dp))
                    }
                }
            }
            if (eyedropper) {
                Text("Tap the image to pick a color.", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            }

            when (view) {
                PickerView.WHEEL -> Row(verticalAlignment = Alignment.CenterVertically) {
                    HueSatWheel(h, sat, v, Modifier.size(110.dp)) { nh, ns -> setHsv(nh, ns, if (v < 0.05f) 1f else v) }
                    Spacer(Modifier.width(8.dp))
                    SaturationBar(h, sat, v, Modifier.width(24.dp).height(110.dp)) { ns -> setHsv(h, ns, if (v < 0.05f) 1f else v) }
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        val hueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, sat, 1f)))
                        val hues = (0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f % 360f, 1f, 1f))) }
                        ChannelRow("Hue", h, 360f, hues, suffix = "°") { setHsv(it.coerceAtMost(359.9f), sat, v) }
                        ChannelRow("Bright", v * 100f, 100f, listOf(Color.Black, hueColor), suffix = "%") { setHsv(h, sat, it / 100f) }
                        if (request.alpha) AlphaRow(color, ::setAlpha)
                    }
                }
                PickerView.SLIDERS -> Column {
                    ChannelSliders(channels, color, h, sat, v, { setArgb(it) }, ::setHsv)
                    if (request.alpha) AlphaRow(color, ::setAlpha)
                }
            }
        }
    }
}

/** How see-through the color is (0 % = not there at all). */
@Composable
private fun AlphaRow(color: Int, onChange: (Int) -> Unit) {
    val full = Color(color or 0xFF000000.toInt())
    ChannelRow("Alpha", (color ushr 24) / 2.55f, 100f, listOf(full.copy(alpha = 0f), full), suffix = "%", checker = true) { onChange((it * 2.55f).roundToInt()) }
}

/** The checkerboard that shows through a see-through color. */
internal fun DrawScope.drawChecker(cell: Float) {
    drawRect(Color(0xFF55555F))
    var y = 0; while (y * cell < size.height) {
        var x = y % 2
        while (x * cell < size.width) {
            val at = Offset(x * cell, y * cell)
            drawRect(Color(0xFFB8B8C0), at, androidx.compose.ui.geometry.Size(min(cell, size.width - at.x), min(cell, size.height - at.y))); x += 2
        }
        y++
    }
}

/** A checkerboard behind the swatch of [argb], only when it is see-through. */
internal fun Modifier.checker(argb: Int): Modifier = if (argb ushr 24 == 255) this else drawBehind { drawChecker(6.dp.toPx()) }

/** Three channel sliders (with value buttons) for the chosen color model. */
@Composable
private fun ChannelSliders(
    set: ChannelSet,
    color: Int,
    h: Float,
    s: Float,
    v: Float,
    setArgb: (Int) -> Unit,
    setHsv: (Float, Float, Float) -> Unit,
) {
    val r = (color shr 16) and 0xFF
    val g = (color shr 8) and 0xFF
    val b = color and 0xFF
    fun rgb(rr: Int, gg: Int, bb: Int) = Color(android.graphics.Color.rgb(rr, gg, bb))
    val hues = (0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f % 360f, 1f, 1f))) }
    when (set) {
        ChannelSet.RGB -> {
            ChannelRow("R", r.toFloat(), 255f, listOf(rgb(0, g, b), rgb(255, g, b))) { setArgb(android.graphics.Color.rgb(it.roundToInt(), g, b)) }
            ChannelRow("G", g.toFloat(), 255f, listOf(rgb(r, 0, b), rgb(r, 255, b))) { setArgb(android.graphics.Color.rgb(r, it.roundToInt(), b)) }
            ChannelRow("B", b.toFloat(), 255f, listOf(rgb(r, g, 0), rgb(r, g, 255))) { setArgb(android.graphics.Color.rgb(r, g, it.roundToInt())) }
        }
        ChannelSet.HSV -> {
            val gray = Color(v, v, v)
            val full = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, 1f, v)))
            val atV1 = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, 1f)))
            ChannelRow("H", h, 360f, hues, suffix = "°") { setHsv(it % 360f, s, v) }
            ChannelRow("S", s * 100f, 100f, listOf(gray, full), suffix = "%") { setHsv(h, it / 100f, v) }
            ChannelRow("V", v * 100f, 100f, listOf(Color.Black, atV1), suffix = "%") { setHsv(h, s, it / 100f) }
        }
        ChannelSet.HSL -> {
            val hsl = rgbToHsl(r, g, b)
            val hh = if (hsl[1] < 1e-3f) h else hsl[0]
            ChannelRow("H", hh, 360f, hues, suffix = "°") { setArgb(hslToRgb(it % 360f, hsl[1], hsl[2])) }
            ChannelRow(
                "S", hsl[1] * 100f, 100f,
                listOf(Color(hslToRgb(hh, 0f, hsl[2])), Color(hslToRgb(hh, 1f, hsl[2]))), suffix = "%",
            ) { setArgb(hslToRgb(hh, it / 100f, hsl[2])) }
            ChannelRow(
                "L", hsl[2] * 100f, 100f,
                listOf(Color.Black, Color(hslToRgb(hh, hsl[1], 0.5f)), Color.White), suffix = "%",
            ) { setArgb(hslToRgb(hh, hsl[1], it / 100f)) }
        }
    }
}

/** Label · gradient slider · value button (tap to type). Values 0..[max]. */
@Composable
private fun ChannelRow(label: String, value: Float, max: Float, gradient: List<Color>, suffix: String = "", checker: Boolean = false, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(40.dp), fontSize = 11.sp)
        FillSlider(
            value.coerceIn(0f, max), 0f..max, onChange, {},
            SliderTrack(dim = false) { s, _, _, _ ->
                if (checker) drawChecker(7.dp.toPx())
                drawRect(Brush.horizontalGradient(gradient, 0f, s.width), size = s)
            },
            Modifier.weight(1f).height(32.dp),
        )
        Spacer(Modifier.width(8.dp))
        ValueButton(value.roundToInt().toString() + suffix, KeyboardType.Number, width = 58) { t ->
            t.filter { it.isDigit() || it == '.' }.toFloatOrNull()?.let { onChange(it.coerceIn(0f, max)) }
        }
    }
}

/**
 * Shows [text] as a small button; tapped, it becomes a text field with the keyboard open
 * (the value selected, so typing replaces it). Done or leaving the field calls [onCommit].
 */
@Composable
private fun ValueButton(text: String, type: KeyboardType, width: Int, onCommit: (String) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    if (!editing) {
        Box(
            Modifier.width(width.dp).height(30.dp).clip(shape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .clickable { editing = true },
            contentAlignment = Alignment.Center,
        ) { Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 1) }
        return
    }
    val commit by rememberUpdatedState(onCommit)
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val start = text.trimEnd('%', '°')
    var field by remember { mutableStateOf(TextFieldValue(start, TextRange(0, start.length))) }
    var focused by remember { mutableStateOf(false) }
    fun finish() {
        if (!editing) return
        editing = false
        commit(field.text)
        keyboard?.hide()
    }
    BasicTextField(
        field, { field = it },
        modifier = Modifier.width(width.dp).height(30.dp)
            .border(2.dp, MaterialTheme.colorScheme.primary, shape)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .focusRequester(focus)
            .onFocusChanged {
                if (it.isFocused) focused = true
                else if (focused) finish()
            },
        singleLine = true,
        textStyle = TextStyle(fontSize = 13.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { finish() }),
    )
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
}

/** One bubble: the old color on the left (tap = back to it), the new one on the right. */
@Composable
private fun NewOld(color: Int, original: Int, onOriginal: () -> Unit) {
    Row(Modifier.size(width = 52.dp, height = 30.dp).clip(RoundedCornerShape(15.dp)).border(1.dp, Color.Gray, RoundedCornerShape(15.dp))) {
        Box(Modifier.weight(1f).height(30.dp).checker(original).background(Color(original)).clickable(onClick = onOriginal))
        Box(Modifier.weight(1f).height(30.dp).checker(color).background(Color(color)))
    }
}

/** Beside the wheel: the saturation alone, full at the top, gray at the bottom, so that the hue stays while it changes. */
@Composable
internal fun SaturationBar(h: Float, s: Float, v: Float, modifier: Modifier, onChange: (Float) -> Unit) {
    val change by rememberUpdatedState(onChange)
    // (its knob stays inside: the ends are half a knob from the edges)
    val end = with(LocalDensity.current) { 5.dp.toPx() }
    fun pick(y: Float, tall: Int) = change((1f - (y - end) / (tall - 2 * end)).coerceIn(0f, 1f))
    Canvas(
        modifier.semantics {
            contentDescription = "Saturation"
            progressBarRangeInfo = ProgressBarRangeInfo(s, 0f..1f)
            setProgress { change(it.coerceIn(0f, 1f)); true }
        }
            .pointerInput(Unit) { detectTapGestures { pick(it.y, size.height) } }
            .pointerInput(Unit) { detectDragGestures(onDragStart = { pick(it.y, size.height) }) { ch, _ -> ch.consume(); pick(ch.position.y, size.height) } },
    ) {
        val r = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx())
        val bright = v.coerceAtLeast(0.15f)
        fun at(k: Float) = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, k, bright)))
        drawRoundRect(Brush.verticalGradient(listOf(at(1f), at(0f)), end, size.height - end), cornerRadius = r)
        drawRoundRect(Color.Gray, cornerRadius = r, style = Stroke(1f * density))
        val y = end + (1f - s) * (size.height - 2 * end)
        val at = Offset(0f, y - end); val knob = androidx.compose.ui.geometry.Size(size.width, 2 * end)
        drawRoundRect(Color.Black, at, knob, r, Stroke(3f * density)); drawRoundRect(Color.White, at, knob, r, Stroke(1.5f * density))
    }
}

/** Hue (angle) / saturation (radius) disk at brightness [v]. */
@Composable
private fun HueSatWheel(h: Float, s: Float, v: Float, modifier: Modifier, onChange: (Float, Float) -> Unit) {
    val change by rememberUpdatedState(onChange)
    fun pick(p: Offset, w: Float, hgt: Float) {
        val c = Offset(w / 2, hgt / 2)
        val r = min(w, hgt) / 2
        val d = p - c
        var ang = (atan2(d.y, d.x) * 180f / PI.toFloat())
        if (ang < 0) ang += 360f
        change(ang, (hypot(d.x, d.y) / r).coerceIn(0f, 1f))
    }
    Canvas(
        modifier
            .pointerInput(Unit) { detectTapGestures { pick(it, size.width.toFloat(), size.height.toFloat()) } }
            .pointerInput(Unit) {
                detectDragGestures(onDragStart = { pick(it, size.width.toFloat(), size.height.toFloat()) }) { ch, _ ->
                    ch.consume()
                    pick(ch.position, size.width.toFloat(), size.height.toFloat())
                }
            },
    ) {
        val r = min(size.width, size.height) / 2
        val c = center
        val hues = (0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f % 360f, 1f, 1f))) }
        drawCircle(Brush.sweepGradient(hues, c), r, c)
        drawCircle(Brush.radialGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), c, r), r, c)
        if (v < 1f) drawCircle(Color.Black.copy(alpha = 1f - v), r, c)
        drawCircle(Color.Gray, r, c, style = Stroke(1f * density))
        val a = h * PI.toFloat() / 180f
        val m = Offset(c.x + cos(a) * s * r, c.y + sin(a) * s * r)
        drawCircle(Color.Black, 8f * density, m, style = Stroke(3f * density))
        drawCircle(Color.White, 8f * density, m, style = Stroke(1.5f * density))
    }
}

private fun parseHex(t: String): Int? {
    val h = t.trim().removePrefix("#")
    val full = when (h.length) {
        3 -> h.map { "$it$it" }.joinToString("")
        6 -> h
        8 -> h
        else -> return null
    }
    return full.toLongOrNull(16)?.let { (if (full.length == 8) it else 0xFF000000 or it).toInt() }
}

/** r,g,b 0..255 -> h (deg), s, l (0..1). */
fun rgbToHsl(r: Int, g: Int, b: Int): FloatArray {
    val rf = r / 255f; val gf = g / 255f; val bf = b / 255f
    val mx = max(rf, max(gf, bf)); val mn = min(rf, min(gf, bf))
    val l = (mx + mn) / 2
    val d = mx - mn
    if (d < 1e-6f) return floatArrayOf(0f, 0f, l)
    val s = d / (1f - abs(2 * l - 1))
    val h = when (mx) {
        rf -> 60f * (((gf - bf) / d) % 6f)
        gf -> 60f * ((bf - rf) / d + 2f)
        else -> 60f * ((rf - gf) / d + 4f)
    }
    return floatArrayOf((h + 360f) % 360f, s, l)
}

fun hslToRgb(h: Float, s: Float, l: Float): Int {
    val c = (1f - abs(2 * l - 1)) * s
    val hp = (h % 360f) / 60f
    val x = c * (1 - abs(hp % 2 - 1))
    val (r1, g1, b1) = when {
        hp < 1 -> Triple(c, x, 0f)
        hp < 2 -> Triple(x, c, 0f)
        hp < 3 -> Triple(0f, c, x)
        hp < 4 -> Triple(0f, x, c)
        hp < 5 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    val m = l - c / 2
    fun ch(f: Float) = ((f + m) * 255f).roundToInt().coerceIn(0, 255)
    return android.graphics.Color.rgb(ch(r1), ch(g1), ch(b1))
}

/**
 * Label, preset swatches, a "custom" swatch (opens the color picker; shows the current color
 * when it is not a preset) and an eyedropper.
 */
@Composable
fun ColorRow(
    label: String,
    selected: Int,
    colors: List<Color>,
    onPick: (Int) -> Unit,
    onCustom: () -> Unit,
    onEyedropper: (() -> Unit)? = null,
    /** Property path: tapping the label opens its small menu (copy / paste / link), holding it the property panel. */
    propPath: String? = null,
) {
    val host = LocalPropHost.current
    Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
        val linked = propPath != null && host?.linked(propPath) == true
        Text(
            label + (if (linked) " ⛓" else "") + (if (propPath != null && host?.input(propPath) == true) " 📌" else ""),
            Modifier.weight(1f).then(
                Modifier.clip(RoundedCornerShape(6.dp)).propTap(propPath),
            ),
            fontSize = 12.sp, maxLines = 2, lineHeight = 13.sp,
            color = if (linked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
            textDecoration = if (propPath != null && host != null) androidx.compose.ui.text.style.TextDecoration.Underline else null,
        )
        val argbs = colors.map { it.toArgb() }
        colors.forEachIndexed { i, c ->
            val sel = argbs[i] == selected
            Box(
                Modifier.padding(2.dp).size(24.dp)
                    .background(c, CircleShape)
                    .border(if (sel) 3.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                    .clickable { onPick(argbs[i]) },
            )
        }
        val custom = selected !in argbs
        Box(
            Modifier.padding(2.dp).size(24.dp)
                .background(Brush.sweepGradient((0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f % 360f, 0.85f, 1f))) }), CircleShape)
                .border(if (custom) 3.dp else 1.dp, if (custom) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                .clickable(onClick = onCustom),
            contentAlignment = Alignment.Center,
        ) {
            if (custom) Box(Modifier.size(12.dp).background(Color(selected), CircleShape).border(1.dp, Color.White, CircleShape))
        }
        if (onEyedropper != null) {
            Box(
                Modifier.padding(start = 2.dp).size(28.dp).clip(CircleShape).clickable(onClick = onEyedropper),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Colorize, "Pick $label from the image", Modifier.size(18.dp)) }
        }
    }
}

/** A color's swatch: a tap opens the color picker, holding it its property panel. */
@Composable
private fun Modifier.swatchTap(label: String, path: String?, onPick: () -> Unit): Modifier {
    val host = LocalPropHost.current
    return combinedClickable(onClickLabel = "Choose $label", onLongClickLabel = "Property panel", onLongClick = if (path != null && host != null) ({ host.open(path) }) else null, onClick = onPick)
}

/** [argb] turned to hue [h]: how saturated, bright and see-through it is stays (so gray, white and black stay as they are). */
internal fun withHue(argb: Int, h: Float): Int {
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(argb, it) }
    hsv[0] = h.coerceIn(0f, 359.9f)
    return android.graphics.Color.HSVToColor(argb ushr 24, hsv)
}

/** The rainbow a hue slider runs through (0 to 360 degrees). */
private val HUE_TRACK = SliderTrack(dim = false) { s, _, _, _ ->
    drawRect(Brush.horizontalGradient((0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f % 360f, 0.9f, 1f))) }, endX = s.width))
}

/**
 * A color in the effect and node menus: a hue slider, and the color itself as a swatch that opens the
 * color picker ([onCustom]: the wheel, the preset colors). [onChange] fires while the slider moves,
 * [onCommit] once when it is let go. [propPath]: a tap on the hue opens its small menu, holding it or the color the property panel.
 */
@Composable
fun HueRow(label: String, selected: Int, onChange: (Int) -> Unit, onCommit: () -> Unit, onCustom: () -> Unit, propPath: String? = null) {
    val hsv = remember(selected) { FloatArray(3).also { android.graphics.Color.colorToHSV(selected, it) } }
    // the color the hue is turned on: the one before the slider was moved, so rounding never adds up
    // into another saturation or brightness; and the hue it was moved to (red is at both ends)
    val moved = remember { object { var from = selected; var made = selected; var hue = hsv[0] } }
    if (selected != moved.made) { moved.from = selected; moved.made = selected; moved.hue = hsv[0] }
    val h = moved.hue
    if (LocalBubbles.current) {
        val c = MaterialTheme.colorScheme
        // the color itself as a button grown onto the box's side
        Row(Modifier.bubble(1.55f), verticalAlignment = Alignment.Top) {
            Box {
                Row {
                    BubbleSlider(
                        label, h, 0f..360f, h, { v -> moved.hue = v; moved.made = withHue(moved.from, v); onChange(moved.made) }, onCommit, { "%.0f°".format(it) }, "%.0f°",
                        Color.hsv(h.coerceIn(0f, 360f) % 360f, 0.85f, 0.95f), propPath, free = false, limited = true, whole = false, modifier = Modifier.width(BUBBLE - 2.dp), pic = BubblePic.HUE,
                    )
                    Box(
                        Modifier.padding(vertical = 4.dp).size(width = 19.dp, height = BUBBLE - 8.dp).clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp)).checker(selected).background(Color(selected))
                            .swatchTap(label, propPath, onCustom),
                    )
                }
            }
        }
        return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            CompactSlider(
                label, h, 0f..360f, h, { v -> moved.hue = v; moved.made = withHue(moved.from, v); onChange(moved.made) }, onCommit, format = "%.0f°",
                icon = Icons.Filled.Palette, track = HUE_TRACK, propPath = propPath,
            )
        }
        Box(
            Modifier.padding(start = 6.dp, end = 2.dp).size(26.dp).clip(CircleShape).checker(selected).background(Color(selected))
                .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape).swatchTap(label, propPath, onCustom),
        )
    }
}
