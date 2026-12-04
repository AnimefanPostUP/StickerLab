package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FormatColorReset
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.InvertColors
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.ShutterSpeed
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsBasketball
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tonality
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FilterDrama
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.BackdropSettings
import com.subspace.stickerlab.data.ColorSettings
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.GIF_DELAYS
import com.subspace.stickerlab.data.KeySettings
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.OUTPUT_SIZES
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.Pattern
import com.subspace.stickerlab.data.PatternBlend
import com.subspace.stickerlab.data.PatternPlace
import com.subspace.stickerlab.data.Preset
import com.subspace.stickerlab.ui.common.CategoryHeader
import com.subspace.stickerlab.ui.common.ColorRow
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.LabTracks
import com.subspace.stickerlab.ui.common.SectionDivider
import com.subspace.stickerlab.ui.common.SliderTrack
import com.subspace.stickerlab.ui.common.Tracks
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val DEF_MOTION = MotionSettings()
private val DEF_COLOR = ColorSettings()
private val DEF_KEY = KeySettings()
private val DEF_BACKDROP = BackdropSettings()
private val DEF_OUTPUT = OutputSettings()

val KEY_COLORS = listOf(Color.White, Color.Black, Color(0xFF00FF00), Color(0xFF0000FF))
val PATTERN_COLORS = listOf(Color(0xFFFFD43B), Color(0xFFFF4D8D), Color(0xFF4DABF7), Color(0xFF51CF66), Color.White, Color.Black)
val TINT_COLORS = listOf(Color(0xFFFF2D55), Color(0xFFFFD43B), Color(0xFF4DABF7), Color(0xFF51CF66), Color(0xFFBE4BDB))
val MATTE_COLORS = listOf(Color.White, Color.Black, Color(0xFFE6DDD4), Color(0xFF0B141A))

/** Which value of an [Fx] a slider edits. */
private enum class Which { AMOUNT, SPEED, EXTRA }

/** One slider of an effect: [min]..[max]; SPEED is whole numbers. */
private class P(
    val label: String,
    val which: Which,
    val min: Float,
    val max: Float,
    val track: SliderTrack,
    val icon: ImageVector? = null,
) {
    val format get() = if (which == Which.SPEED) "%.0f×" else "%.2f"
    fun get(fx: Fx) = when (which) {
        Which.AMOUNT -> fx.amount
        Which.SPEED -> fx.speed.toFloat()
        Which.EXTRA -> fx.extra
    }
    fun set(fx: Fx, v: Float) = when (which) {
        Which.AMOUNT -> fx.copy(amount = v)
        Which.SPEED -> fx.copy(speed = v.roundToInt())
        Which.EXTRA -> fx.copy(extra = v)
    }
}

private fun amount(label: String, track: SliderTrack = Tracks.Plain, max: Float = 1f) = P(label, Which.AMOUNT, 0f, max, track)
private fun speed(label: String, min: Int, max: Int) = P(label, Which.SPEED, min.toFloat(), max.toFloat(), LabTracks.Speed, Icons.Filled.Speed)
private fun extra(label: String, track: SliderTrack = Tracks.Plain) = P(label, Which.EXTRA, 0f, 1f, track)

/**
 * One effect: the main slider (tap its name to switch the effect on / off; dragging switches it
 * on), and while on, its other sliders indented below.
 */
@Composable
private fun FxBlock(
    label: String,
    icon: ImageVector,
    fx: Fx,
    default: Fx,
    main: P,
    subs: List<P>,
    onChange: (Fx) -> Unit,
    commit: () -> Unit,
    more: @Composable () -> Unit = {},
) {
    CompactSlider(
        label, main.get(fx), main.min..main.max, main.get(default),
        { v -> onChange(main.set(fx.copy(on = true), v)) }, commit, main.format,
        icon = icon, track = main.track, enabled = fx.on,
        onToggle = { on -> onChange(fx.copy(on = on)); commit() },
    )
    if (fx.on) {
        Column(Modifier.padding(start = 14.dp)) {
            subs.forEach { p ->
                CompactSlider(
                    p.label, p.get(fx), p.min..p.max, p.get(default),
                    { v -> onChange(p.set(fx, v)) }, commit, p.format, icon = p.icon, track = p.track,
                )
            }
            more()
        }
    }
}

@Composable
fun Hint(text: String) {
    Text(
        text, fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
    )
}

// ---- Motion ---------------------------------------------------------------------------------

@Composable
fun MotionPanel(doc: AnimDoc, vm: EditorViewModel) {
    val m = doc.motion
    val set: (MotionSettings.() -> MotionSettings) -> Unit = { f -> vm.update { it.copy(motion = it.motion.f()) } }
    val commit = vm::commit
    CategoryHeader("Motion", Icons.Filled.Animation, m.on) { on -> vm.edit { it.copy(motion = it.motion.copy(on = on)) } }
    FxBlock("Bounce", Icons.Filled.SportsBasketball, m.bounce, DEF_MOTION.bounce, amount("Bounce", LabTracks.Height),
        listOf(speed("Bounces", 1, 8), extra("Squash", Tracks.Width)), { set { copy(bounce = it) } }, commit)
    FxBlock("Squeeze", Icons.Filled.Compress, m.squeeze, DEF_MOTION.squeeze, amount("Squeeze", Tracks.Width),
        listOf(speed("Squeezes", 1, 8), extra("Jelly", Tracks.Smoothing)), { set { copy(squeeze = it) } }, commit)
    FxBlock("Wobble", Icons.Filled.Vibration, m.wobble, DEF_MOTION.wobble, amount("Wobble", LabTracks.Angle),
        listOf(speed("Swings", 1, 8)), { set { copy(wobble = it) } }, commit)
    FxBlock("Spin", Icons.Filled.Rotate90DegreesCw, m.spin, DEF_MOTION.spin, P("Spin", Which.SPEED, -4f, 4f, LabTracks.Speed),
        listOf(extraAsAmount("Ease")), { set { copy(spin = it) } }, commit)
    FxBlock("Roll", Icons.AutoMirrored.Filled.RotateRight, m.roll, DEF_MOTION.roll, P("Roll", Which.SPEED, -3f, 3f, LabTracks.Speed),
        listOf(extraAsAmount("Hop")), { set { copy(roll = it) } }, commit)
    FxBlock("Pulse", Icons.Filled.Favorite, m.pulse, DEF_MOTION.pulse, amount("Pulse", Tracks.Width),
        listOf(speed("Beats", 1, 8), extra("Heartbeat")), { set { copy(pulse = it) } }, commit)
    FxBlock("Shake", Icons.Filled.Vibration, m.shake, DEF_MOTION.shake, amount("Shake", Tracks.Noise),
        listOf(speed("Rate", 1, 16), extra("Twist", LabTracks.Angle)), { set { copy(shake = it) } }, commit)
    FxBlock("Hover", Icons.Filled.FilterDrama, m.hover, DEF_MOTION.hover, amount("Hover", LabTracks.Height),
        listOf(speed("Cycles", 1, 4), extra("Drift")), { set { copy(hover = it) } }, commit)
    FxBlock("Flip", Icons.Filled.Flip, m.flip, DEF_MOTION.flip, P("Flip", Which.SPEED, -3f, 3f, LabTracks.Speed),
        listOf(extraAsAmount("Ease")), { set { copy(flip = it) } }, commit)
    Hint(
        "Tap a name to switch that motion on / off; effects combine. Every motion repeats a whole number " +
            "of times per loop, so the GIF loops seamlessly. Spin, roll and flip: negative = other direction.",
    )
}

/** An "amount" slider shown as a sub slider (spin / roll / flip use speed as their main value). */
private fun extraAsAmount(label: String) = P(label, Which.AMOUNT, 0f, 1f, Tracks.Plain)

// ---- Color ----------------------------------------------------------------------------------

@Composable
fun ColorPanel(doc: AnimDoc, vm: EditorViewModel, onTintColor: () -> Unit) {
    val c = doc.color
    val set: (ColorSettings.() -> ColorSettings) -> Unit = { f -> vm.update { it.copy(color = it.color.f()) } }
    val commit = vm::commit
    CategoryHeader("Color", Icons.Filled.Palette, c.on) { on -> vm.edit { it.copy(color = it.color.copy(on = on)) } }
    FxBlock("Hue cycle", Icons.Filled.Palette, c.hueCycle, DEF_COLOR.hueCycle, amount("Hue cycle", Tracks.Hue),
        listOf(P("Turns", Which.SPEED, -4f, 4f, LabTracks.Speed, Icons.Filled.Speed)), { set { copy(hueCycle = it) } }, commit)
    FxBlock("Rainbow", Icons.Filled.Gradient, c.rainbow, DEF_COLOR.rainbow, amount("Rainbow", LabTracks.Rainbow),
        listOf(P("Passes", Which.SPEED, -4f, 4f, LabTracks.Speed, Icons.Filled.Speed), extra("Band width", Tracks.Width)),
        { set { copy(rainbow = it) } }, commit,
    ) {
        CompactSlider("Angle", c.rainbowAngle, 0f..180f, DEF_COLOR.rainbowAngle, { v -> set { copy(rainbowAngle = v) } }, commit, "%.0f°", icon = Icons.Filled.Straighten, track = LabTracks.Angle)
    }
    FxBlock("Strobe", Icons.Filled.FlashOn, c.strobe, DEF_COLOR.strobe, amount("Strobe", LabTracks.Strobe),
        listOf(speed("Flashes", 1, 16)), { set { copy(strobe = it) } }, commit)
    FxBlock("Tint pulse", Icons.Filled.WaterDrop, c.tint, DEF_COLOR.tint, amount("Tint pulse", Tracks.Saturation),
        listOf(speed("Pulses", 1, 8)), { set { copy(tint = it) } }, commit,
    ) {
        ColorRow(
            "Tint color", c.tintArgb, TINT_COLORS,
            onPick = { v -> vm.edit { it.copy(color = it.color.copy(tintArgb = v, tint = it.color.tint.copy(on = true))) } },
            onCustom = onTintColor,
        )
    }
    FxBlock("Invert flash", Icons.Filled.InvertColors, c.invert, DEF_COLOR.invert, amount("Invert flash", LabTracks.Invert),
        listOf(speed("Flashes", 1, 8)), { set { copy(invert = it) } }, commit)
    SectionDivider()
    CompactSlider("Brightness", c.brightness, -1f..1f, 0f, { v -> set { copy(brightness = v) } }, commit, icon = Icons.Filled.Brightness6, track = Tracks.Exposure)
    CompactSlider("Contrast", c.contrast, -1f..1f, 0f, { v -> set { copy(contrast = v) } }, commit, icon = Icons.Filled.Contrast, track = Tracks.Contrast)
    CompactSlider("Saturation", c.saturation, -1f..1f, 0f, { v -> set { copy(saturation = v) } }, commit, icon = Icons.Filled.Tonality, track = Tracks.Saturation)
    Hint("Hue cycle turns all colors around the color wheel; Rainbow paints moving bands over the colors (black lines stay black).")
}

// ---- Key ------------------------------------------------------------------------------------

@Composable
fun KeyPanel(doc: AnimDoc, vm: EditorViewModel, onCustom: () -> Unit, onEyedrop: () -> Unit) {
    val k = doc.key
    val set: (KeySettings.() -> KeySettings) -> Unit = { f -> vm.update { it.copy(key = it.key.f()) } }
    val commit = vm::commit
    CategoryHeader("Color key", Icons.Filled.FormatColorReset, k.on) { on -> vm.edit { it.copy(key = it.key.copy(on = on)) } }
    ColorRow(
        "Key color", k.colorArgb, KEY_COLORS,
        onPick = { v -> vm.edit { it.copy(key = it.key.copy(colorArgb = v, on = true)) } },
        onCustom = onCustom,
        onEyedropper = onEyedrop,
    )
    CompactSlider("Tolerance", k.tolerance, 0f..1f, DEF_KEY.tolerance, { v -> set { copy(tolerance = v, on = true) } }, commit, icon = Icons.Filled.Opacity, track = Tracks.Tolerance)
    CompactSlider("Softness", k.softness, 0f..1f, DEF_KEY.softness, { v -> set { copy(softness = v, on = true) } }, commit, icon = Icons.Filled.BlurOn, track = Tracks.Softness)
    SectionDivider()
    CompactToggle("Only connected to the outside (keeps white eyes etc.)", k.contiguous) { v ->
        vm.edit { it.copy(key = it.key.copy(contiguous = v)) }
    }
    CompactToggle("Invert: keep only the key color", k.invert) { v -> vm.edit { it.copy(key = it.key.copy(invert = v)) } }
    Hint(
        "Removes a color: StickerCreator's white border, a green screen, a paper background. With the " +
            "backdrop set to \"Keyed area\" the removed part is filled with a moving pattern instead.",
    )
}

// ---- Backdrop -------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackdropPanel(doc: AnimDoc, vm: EditorViewModel, onColor: (Boolean) -> Unit) {
    val b = doc.backdrop
    val set: (BackdropSettings.() -> BackdropSettings) -> Unit = { f -> vm.update { it.copy(backdrop = it.backdrop.f()) } }
    val edit: (BackdropSettings.() -> BackdropSettings) -> Unit = { f -> vm.edit { it.copy(backdrop = it.backdrop.f().copy(on = true)) } }
    val commit = vm::commit
    CategoryHeader("Backdrop", Icons.Filled.Wallpaper, b.on) { on -> vm.edit { it.copy(backdrop = it.backdrop.copy(on = on)) } }
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().height(34.dp)) {
        PatternPlace.entries.forEachIndexed { i, p ->
            SegmentedButton(
                selected = b.place == p, onClick = { edit { copy(place = p) } },
                shape = SegmentedButtonDefaults.itemShape(i, PatternPlace.entries.size), icon = {},
            ) { Text(p.label, fontSize = 12.sp, maxLines = 1) }
        }
    }
    if (b.place == PatternPlace.KEYED && !doc.key.on) {
        Hint("\"Keyed area\" fills what the color key removes: switch on the Key tab (e.g. key the white border).")
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 2.dp)) {
        Pattern.entries.forEach { p ->
            FilterChip(
                selected = b.pattern == p, onClick = { edit { copy(pattern = p) } },
                label = { Text(p.label, fontSize = 12.sp) }, modifier = Modifier.height(30.dp),
            )
        }
    }
    val twoColors = b.pattern !in listOf(Pattern.SOLID, Pattern.RAINBOW)
    if (b.pattern != Pattern.RAINBOW) {
        ColorRow(if (twoColors) "Color 1" else "Color", b.colorA, PATTERN_COLORS, onPick = { v -> edit { copy(colorA = v) } }, onCustom = { onColor(true) })
    }
    if (twoColors) {
        ColorRow("Color 2", b.colorB, PATTERN_COLORS, onPick = { v -> edit { copy(colorB = v) } }, onCustom = { onColor(false) })
    }
    if (b.pattern != Pattern.SOLID) {
        CompactSlider("Speed", b.speed.toFloat(), -4f..4f, DEF_BACKDROP.speed.toFloat(), { v -> set { copy(speed = v.roundToInt(), on = true) } }, commit, "%.0f×", icon = Icons.Filled.Speed, track = LabTracks.Speed)
    }
    if (b.pattern !in listOf(Pattern.SOLID, Pattern.FLASH)) {
        CompactSlider("Size", b.scale, 0f..1f, DEF_BACKDROP.scale, { v -> set { copy(scale = v, on = true) } }, commit, icon = Icons.Filled.PhotoSizeSelectLarge, track = Tracks.Width)
        CompactSlider("Angle", b.angle, 0f..180f, DEF_BACKDROP.angle, { v -> set { copy(angle = v, on = true) } }, commit, "%.0f°", icon = Icons.Filled.Straighten, track = LabTracks.Angle)
    }
    CompactSlider("Opacity", b.opacity, 0f..1f, DEF_BACKDROP.opacity, { v -> set { copy(opacity = v, on = true) } }, commit, icon = Icons.Filled.Opacity, track = Tracks.Overlay)
    if (b.place == PatternPlace.INSIDE) {
        Text("Blend with the sticker", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PatternBlend.entries.forEach { m ->
                FilterChip(
                    selected = b.blend == m, onClick = { edit { copy(blend = m) } },
                    label = { Text(m.label, fontSize = 12.sp) }, modifier = Modifier.height(30.dp),
                )
            }
        }
    }
    Hint(
        "Behind: fills the whole frame (the GIF is then not transparent). Inside sticker: the pattern only " +
            "on the sticker (masked by its shape). Keyed area: only where the color key removed pixels.",
    )
}

// ---- Output ---------------------------------------------------------------------------------

@Composable
fun OutputPanel(doc: AnimDoc, vm: EditorViewModel, onMatte: () -> Unit, onMakeDefault: () -> Unit) {
    val o = doc.output
    val set: (OutputSettings.() -> OutputSettings) -> Unit = { f -> vm.update { it.copy(output = it.output.f()) } }
    val commit = vm::commit
    Text(
        "${o.size} × ${o.size} px · ${o.frames} frames · %.2f s · %.1f fps".format(o.seconds, o.fps),
        fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
    )
    val sizeIdx = OUTPUT_SIZES.indexOf(o.size).takeIf { it >= 0 } ?: OUTPUT_SIZES.indexOf(512)
    CompactSlider(
        "Size", sizeIdx.toFloat(), 0f..(OUTPUT_SIZES.size - 1f), OUTPUT_SIZES.indexOf(DEF_OUTPUT.size).toFloat(),
        { v -> set { copy(size = OUTPUT_SIZES[v.roundToInt()]) } }, commit,
        icon = Icons.Filled.AspectRatio, track = Tracks.Width,
        valueText = { v -> "${OUTPUT_SIZES[v.roundToInt().coerceIn(0, OUTPUT_SIZES.lastIndex)]}" },
    )
    CompactSlider("Sticker size", o.stickerScale, 0.3f..1f, DEF_OUTPUT.stickerScale, { v -> set { copy(stickerScale = v) } }, commit, icon = Icons.Filled.Crop, track = Tracks.Width)
    CompactSlider("Frames", o.frames.toFloat(), 6f..90f, DEF_OUTPUT.frames.toFloat(), { v -> set { copy(frames = v.roundToInt()) } }, commit, "%.0f", icon = Icons.Filled.Layers, track = LabTracks.Speed)
    val delayIdx = GIF_DELAYS.indexOf(o.delayCs).takeIf { it >= 0 } ?: GIF_DELAYS.indexOf(5)
    // faster (shorter delay) to the right
    CompactSlider(
        "Frame rate", (GIF_DELAYS.size - 1 - delayIdx).toFloat(), 0f..(GIF_DELAYS.size - 1f),
        (GIF_DELAYS.size - 1 - GIF_DELAYS.indexOf(DEF_OUTPUT.delayCs)).toFloat(),
        { v -> set { copy(delayCs = GIF_DELAYS[GIF_DELAYS.size - 1 - v.roundToInt()]) } }, commit,
        icon = Icons.Filled.ShutterSpeed, track = LabTracks.Speed,
        valueText = { v -> "%.0f fps".format(100f / GIF_DELAYS[GIF_DELAYS.size - 1 - v.roundToInt().coerceIn(0, GIF_DELAYS.lastIndex)]) },
    )
    SectionDivider()
    CompactToggle("Transparent background", o.transparent) { v -> vm.edit { it.copy(output = it.output.copy(transparent = v)) } }
    ColorRow(
        if (o.transparent) "Edge color (chat background)" else "Background color", o.matteArgb, MATTE_COLORS,
        onPick = { v -> vm.edit { it.copy(output = it.output.copy(matteArgb = v)) } },
        onCustom = onMatte,
    )
    CompactSlider("Colors", o.colors.toFloat(), 16f..256f, DEF_OUTPUT.colors.toFloat(), { v -> set { copy(colors = v.roundToInt()) } }, commit, "%.0f", icon = Icons.Filled.Palette, track = Tracks.Levels)
    CompactToggle("Dither (smoother gradients, larger file)", o.dither) { v -> vm.edit { it.copy(output = it.output.copy(dither = v)) } }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
        FilledTonalButton(onClick = onMakeDefault, modifier = Modifier.height(34.dp)) {
            Icon(Icons.Filled.SettingsBackupRestore, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Use for new projects", fontSize = 12.sp)
        }
    }
    Hint(
        "GIF transparency is on / off per pixel: soft edges are blended with the edge color. Pick the " +
            "background the GIF will be seen on (white or dark chat) for clean edges. Fewer colors and frames = smaller file.",
    )
}

// ---- Presets --------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun PresetsPanel(
    presets: List<Preset>,
    thumbs: Map<Preset, List<ImageBitmap>>,
    onApply: (Preset) -> Unit,
    onDelete: (Preset) -> Unit,
    onSave: () -> Unit,
) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(90); tick++ } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Tap to apply · hold your own to delete", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).padding(start = 4.dp))
        FilledTonalButton(onClick = onSave, modifier = Modifier.height(32.dp)) {
            Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Save look", fontSize = 12.sp)
        }
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    ) {
        presets.forEach { p ->
            val frames = thumbs[p]
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(76.dp).clip(RoundedCornerShape(10.dp))
                    .combinedClickable(onClick = { onApply(p) }, onLongClick = { if (!p.builtIn) onDelete(p) })
                    .padding(2.dp),
            ) {
                Box(
                    Modifier.size(70.dp).clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .then(if (!p.builtIn) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    if (frames != null && frames.isNotEmpty()) {
                        Image(
                            frames[tick % frames.size], p.name, Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium,
                        )
                    } else {
                        Icon(Icons.Filled.Animation, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                    }
                }
                Text(p.name, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
