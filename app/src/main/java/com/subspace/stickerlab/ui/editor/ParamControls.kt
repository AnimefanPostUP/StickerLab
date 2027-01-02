package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.isDirection
import com.subspace.stickerlab.ui.common.toggleMark
import com.subspace.stickerlab.ui.common.propTap
import com.subspace.stickerlab.ui.common.slim
import com.subspace.stickerlab.ui.common.packable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.Anchor
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.AnchorRef
import com.subspace.stickerlab.data.Directions
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.LabTracks
import com.subspace.stickerlab.ui.common.LocalPropHost
import com.subspace.stickerlab.ui.common.SliderTrack
import com.subspace.stickerlab.ui.common.Tracks

fun trackOf(h: TrackHint): SliderTrack = when (h) {
    TrackHint.PLAIN -> Tracks.Plain
    TrackHint.SPEED -> LabTracks.Speed
    TrackHint.ANGLE -> LabTracks.Angle
    TrackHint.HUE -> Tracks.Hue
    TrackHint.WIDTH -> Tracks.Width
    TrackHint.HEIGHT -> LabTracks.Height
    TrackHint.NOISE -> Tracks.Noise
    TrackHint.RAINBOW -> LabTracks.Rainbow
    TrackHint.STROBE -> LabTracks.Strobe
    TrackHint.INVERT -> LabTracks.Invert
    TrackHint.SATURATION -> Tracks.Saturation
    TrackHint.EXPOSURE -> Tracks.Exposure
    TrackHint.CONTRAST -> Tracks.Contrast
    TrackHint.SOFTNESS -> Tracks.Softness
    TrackHint.OPACITY -> Tracks.Overlay
    TrackHint.VIEW_ANGLE -> LabTracks.ViewAngle
    TrackHint.LAYERS -> LabTracks.Layers
    TrackHint.DEPTH -> LabTracks.Depth
}

private fun fmt(spec: ParamSpec) = spec.format ?: when (spec.kind) {
    ParamKind.INT -> "%.0f"
    else -> if (spec.max - spec.min > 20f) "%.0f" else "%.2f"
}

/**
 * One value of an effect / particle system, edited the way its spec says: a slider (numbers),
 * chips (choices) or a switch. [path] = its property path (copy / paste / link popup).
 * [ownRange] = the slider runs over the value's own range when one is set (property panel ›
 * Range); off where the caller sets the range itself.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParamControl(
    spec0: ParamSpec,
    value: Float,
    onChange: (Float) -> Unit,
    onCommit: () -> Unit,
    path: String?,
    icon: ImageVector? = null,
    ownRange: Boolean = true,
    /** The slider's track instead of the spec's ([trackOf]). */
    track: SliderTrack? = null,
    /** The slider's color, as of what it belongs to. */
    tint: androidx.compose.ui.graphics.Color? = null,
    /** The effect whose value it is: a choice between its palettes shows their colors. */
    effect: com.subspace.stickerlab.data.EffectType? = null,
) {
    val host = LocalPropHost.current
    val icon = icon ?: paramIcon(spec0.key, spec0.label)
    val spec = spec0OrRanged(spec0, path, host, ownRange)
    // a direction: an arrow turned to where it should point
    if (spec0.isDirection && (path == null || host?.extras(path) == null)) {
        com.subspace.stickerlab.ui.common.DirectionDial(spec.label, value, spec.min..spec.max, spec.default, { v -> onChange(spec.clamp(v)) }, onCommit, fmt(spec), path, tint, zero = com.subspace.stickerlab.data.Directions.zeroOf(spec.key, effect))
        return
    }
    // other angles: a button opens the rotation panel (dial, snapping, ±5 / ±20, 90°)
    // (a bubble has that button in its strip)
    if (spec.kind == ParamKind.FLOAT && spec.track == com.subspace.stickerlab.data.TrackHint.ANGLE && path != null && host != null && !com.subspace.stickerlab.ui.common.LocalBubbles.current) {
        Row(Modifier.then(if (com.subspace.stickerlab.ui.common.LocalSqueezed.current && host.extras(path) == null) Modifier.packable() else Modifier), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                CompactSlider(
                    spec.label, value, spec.min..spec.max, spec.default,
                    { v -> onChange(spec.clamp(v)) }, onCommit, fmt(spec),
                    icon = icon, track = track ?: trackOf(spec.track), propPath = path, ownRange = ownRange,
                )
            }
            MiniDial(value, "Rotation panel") { host.rotate(path) }
        }
        return
    }
    when (spec.kind) {
        ParamKind.FLOAT, ParamKind.INT -> androidx.compose.runtime.CompositionLocalProvider(com.subspace.stickerlab.ui.common.LocalFromTop provides spec.fromTop) { CompactSlider(
            spec.label, value, spec.min..spec.max, spec.default,
            { v -> onChange(spec.clamp(v)) }, onCommit, fmt(spec),
            icon = icon, track = track ?: trackOf(spec.track), propPath = path, whole = spec.kind == ParamKind.INT, tint = tint, ownRange = ownRange,
        ) }
        ParamKind.BOOL -> CompactToggle(spec.label, value > 0.5f, propPath = path) { v -> onChange(if (v) 1f else 0f); onCommit() }
        ParamKind.CHOICE -> if (effect != null && com.subspace.stickerlab.anim.PalettePreviews.has(effect, spec.key)) {
            PaletteGrid(effect, spec, value, path, onChange, onCommit)
        } else if (com.subspace.stickerlab.ui.common.LocalBubbles.current) {
            SideChoice(spec, value, path, onChange, onCommit); PickHint(spec, value)
        } else if (Directions.signs(spec).isNotEmpty()) {
            DirectionRow(spec, value, Directions.signs(spec), path) { onChange(it); onCommit() }
        } else if (spec.menu) ChoiceMenuRow(spec, value, path) { onChange(it); onCommit() } else {
            val icons = LocalChoicePictures.current?.invoke(spec) ?: remember(spec) { ChoiceIcons.of(spec) }
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    spec.label, fontSize = 12.sp,
                    modifier = Modifier.padding(start = 4.dp, end = 6.dp)
                        .clip(RoundedCornerShape(6.dp)).propTap(path),
                )
                if (icons != null) Text(pickedName(spec, value), fontSize = 11.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (icons != null) { ChoiceIconRow(spec, icons, value, onChange, onCommit); PickHint(spec, value); return }
            com.subspace.stickerlab.ui.common.ChoiceBar(
                spec.options.indices.toList(), { Math.round(value) == it }, { spec.options[it] },
            ) { onChange(it.toFloat()); onCommit() }
            PickRow(spec, value, onChange, onCommit)
        }
    }
}

/** The palettes of [effect] as a grid: each a rounded bar holding its colors from left to right, its name under it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaletteGrid(effect: com.subspace.stickerlab.data.EffectType, spec: ParamSpec, value: Float, path: String?, onChange: (Float) -> Unit, onCommit: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val at = Math.round(value)
    val palettes = remember(effect, spec) { spec.options.indices.map { com.subspace.stickerlab.anim.PalettePreviews.of(effect, spec.key, it) } }
    Text(spec.label, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 3.dp).clip(RoundedCornerShape(6.dp)).propTap(path))
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        spec.options.indices.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { i ->
                    val on = i == at
                    val shape = RoundedCornerShape(10.dp)
                    Column(
                        Modifier.weight(1f).clip(shape).border(if (on) 2.dp else 1.dp, if (on) c.primary else c.outlineVariant, shape)
                            .clickable { onChange(i.toFloat()); onCommit() }.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(Modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(7.dp))) {
                            val cols = palettes.getOrNull(i)
                            if (cols == null) Box(Modifier.fillMaxSize().background(c.surfaceVariant), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Palette, null, Modifier.size(16.dp), tint = c.onSurfaceVariant) }
                            else cols.forEach { col -> Box(Modifier.weight(1f).fillMaxHeight().background(Color(col))) }
                        }
                        Text(spec.options[i], fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) c.primary else c.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                if (row.size < 2) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** A choice as one row: its name (its menus: [propTap] of [path]) and what is picked, which opens the list of all options. */
@Composable
private fun ChoiceMenuRow(spec: ParamSpec, value: Float, path: String?, onPick: (Float) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val at = Math.round(value)
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            spec.label, fontSize = 12.sp,
            modifier = Modifier.padding(start = 4.dp, end = 8.dp)
                .clip(RoundedCornerShape(6.dp)).propTap(path),
        )
        Box(Modifier.weight(1f)) {
            Row(
                Modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable(onClickLabel = spec.label) { open = true }.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(spec.options.getOrElse(at) { "" }, Modifier.weight(1f), fontSize = 12.sp, maxLines = 1)
                Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp))
            }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                spec.options.forEachIndexed { i, o ->
                    DropdownMenuItem(text = { Text(o + if (i == at) " ✓" else "", fontSize = 13.sp) }, onClick = { open = false; onPick(i.toFloat()) })
                }
            }
        }
    }
}

/** [spec] with the slider range set for [path], if any (numbers only). */
private fun spec0OrRanged(spec: ParamSpec, path: String?, host: com.subspace.stickerlab.ui.common.PropHost?, ownRange: Boolean): ParamSpec {
    if (!ownRange || path == null || host == null) return spec
    if (spec.kind != ParamKind.FLOAT && spec.kind != ParamKind.INT) return spec
    val r = host.range(path) ?: return spec
    return spec.copy(min = r.start, max = r.endInclusive)
}

/** Red of every remove / delete button. */
val DANGER = Color(0xFFE53935)

/** Text button colors of a remove / delete button (red). */
@Composable
fun DangerText() = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = DANGER)

/** True for a button that removes or deletes something (shown red). */
fun isDanger(icon: ImageVector, label: String) =
    icon == Icons.Filled.Delete || icon == Icons.Filled.DeleteForever ||
        label.startsWith("Delete") || label.startsWith("Remove")

/** Small round icon button; remove / delete buttons are red unless [tint] says otherwise. */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun MiniButton(
    icon: ImageVector, label: String, enabled: Boolean = true, tint: Color = Color.Unspecified,
    /** Held: this instead of [onClick] (null = an ordinary button). */
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val c = when {
        tint != Color.Unspecified -> tint
        isDanger(icon, label) -> DANGER
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    if (onLongClick == null) {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(30.dp)) {
            Icon(icon, label, Modifier.size(18.dp), tint = if (enabled) c else c.copy(alpha = 0.38f))
        }
        return
    }
    Box(
        Modifier.size(30.dp).clip(androidx.compose.foundation.shape.CircleShape)
            .then(Modifier.combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLongClick)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(18.dp), tint = if (enabled) c else c.copy(alpha = 0.38f))
    }
}

/**
 * Which point an effect turns / starts at: its default, a named anchor, or an own point (placed
 * on the preview), with the follow switches (move / scale / rotate). [path] = the anchor's
 * property path (copy / paste / link popup).
 */
@Composable
fun AnchorRow(
    label: String,
    ref: AnchorRef,
    defaultLabel: String,
    anchors: List<Anchor>,
    path: String,
    onChange: (AnchorRef) -> Unit,
    onPlace: () -> Unit,
    onNewAnchor: () -> Unit,
    /** Opens the popup of the whole effect (copy / paste / link its settings). */
    onEffectMenu: (() -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    val host = LocalPropHost.current
    val linked = host?.linked(path) == true
    val current = when (ref.mode) {
        AnchorMode.DEFAULT -> "Default: $defaultLabel"
        AnchorMode.NAMED -> anchors.firstOrNull { it.id == ref.anchorId }?.name?.let { "⚓ $it" } ?: "(deleted anchor)"
        AnchorMode.CUSTOM -> "Own point"
    }
    val bubbles = com.subspace.stickerlab.ui.common.LocalBubbles.current
    Row(Modifier.slim(if (ref.mode == AnchorMode.NAMED) 130 else 230, 36).fillMaxWidth().height(if (bubbles) 36.dp else 34.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!bubbles) Icon(
            Icons.Filled.PushPin, null, Modifier.size(15.dp),
            tint = if (ref.mode == AnchorMode.DEFAULT) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
        )
        if (!bubbles) {
            Spacer(Modifier.width(6.dp))
            Text(label + if (linked) " ⛓" else "", fontSize = 12.sp, modifier = Modifier.width(56.dp))
        }
        Box(Modifier.weight(1f)) {
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).combinedClickable(onLongClickLabel = "Property panel", onLongClick = { host?.open(path) }) { open = true }.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (bubbles) Icon(Icons.Filled.MyLocation, "$label: $current", Modifier.padding(end = 5.dp).size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text(if (bubbles) current.removePrefix("Default: element ").replaceFirstChar { it.uppercase() } else current, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f, fill = false))
                Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp))
            }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                // a grid of tiles, their icons moving slowly (one clock for all of them)
                val clock = androidx.compose.animation.core.rememberInfiniteTransition(label = "anchorTiles")
                val swing by clock.animateFloat(
                    -1f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(2600, easing = androidx.compose.animation.core.FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "swing",
                )
                @Composable
                fun tile(icon: ImageVector, text: String, tint: Color, move: Int, onClick: () -> Unit) {
                    Column(
                        Modifier.width(78.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            icon, null,
                            Modifier.size(26.dp).graphicsLayer {
                                when (move) {
                                    0 -> rotationZ = swing * 12f
                                    1 -> { val k = 1f + 0.12f * swing; scaleX = k; scaleY = k }
                                    else -> translationY = swing * 2.dp.toPx()
                                }
                            },
                            tint = tint,
                        )
                        Text(text, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 3.dp))
                    }
                }
                val base = MaterialTheme.colorScheme.onSurfaceVariant
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(Modifier.width(246.dp).padding(horizontal = 4.dp), maxItemsInEachRow = 3) {
                    tile(Icons.Filled.PushPin, "Default: $defaultLabel", base, 0) { open = false; onChange(ref.copy(mode = AnchorMode.DEFAULT)) }
                    anchors.forEach { a -> tile(Icons.Filled.PushPin, a.name.ifBlank { "Anchor" }, Color(a.colorArgb), 1) { open = false; onChange(ref.copy(mode = AnchorMode.NAMED, anchorId = a.id)) } }
                    tile(Icons.Filled.MyLocation, "Own point (tap the preview)", MaterialTheme.colorScheme.primary, 1) { open = false; onChange(ref.copy(mode = AnchorMode.CUSTOM)); onPlace() }
                    tile(Icons.Filled.AddLocationAlt, "New named anchor", MaterialTheme.colorScheme.primary, 2) { open = false; onNewAnchor() }
                }
                // (no buttons of their own with bubbles)
                if (bubbles && host != null) DropdownMenuItem(text = { Text("Copy / paste / link this") }, leadingIcon = { Icon(Icons.Filled.PushPin, null) }, onClick = { open = false; host.open(path) })
                if (bubbles && onEffectMenu != null) DropdownMenuItem(text = { Text("Copy / paste / link all settings") }, leadingIcon = { Icon(Icons.Filled.MoreVert, null) }, onClick = { open = false; onEffectMenu() })
            }
        }
        if (bubbles && ref.mode != AnchorMode.NAMED) FollowPictures(ref.followMove, ref.followScale, ref.followRotate) { m, s, r -> onChange(ref.copy(followMove = m, followScale = s, followRotate = r)) }
        if (ref.mode == AnchorMode.CUSTOM && !bubbles) MiniButton(Icons.Filled.MyLocation, "Place on the preview", onClick = onPlace)
        if (host != null && !bubbles) MiniButton(Icons.Filled.PushPin, "Copy / paste / link the anchor setting") { host.open(path) }
        if (onEffectMenu != null && !bubbles) MiniButton(Icons.Filled.MoreVert, "Copy / paste / link these settings", onClick = onEffectMenu)
    }
    if (ref.mode != AnchorMode.NAMED && !bubbles) {
        FollowRow(ref.followMove, ref.followScale, ref.followRotate) { m, s, r -> onChange(ref.copy(followMove = m, followScale = s, followRotate = r)) }
    }
}

/** The three "follows the transform" switches of an anchor. */
@Composable
fun FollowRow(move: Boolean, scale: Boolean, rotate: Boolean, title: String = "Follows", onChange: (Boolean, Boolean, Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 21.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FilterChip(move, { onChange(!move, scale, rotate) }, label = { Text("Move", fontSize = 11.sp) }, modifier = Modifier.height(26.dp).toggleMark(move))
        FilterChip(scale, { onChange(move, !scale, rotate) }, label = { Text("Scale", fontSize = 11.sp) }, modifier = Modifier.height(26.dp).toggleMark(scale))
        FilterChip(rotate, { onChange(move, scale, !rotate) }, label = { Text("Rotate", fontSize = 11.sp) }, modifier = Modifier.height(26.dp).toggleMark(rotate))
    }
}


/** A fitting icon for a slider from its key / label (first match wins), so the labels are easy to scan. */
fun paramIcon(key: String, label: String): ImageVector {
    val k = (key + " " + label).lowercase()
    fun has(vararg w: String) = w.any { it in k }
    return when {
        has("opacity", "alpha", "transparen", "strength", "intensity", "amount", "mix") -> Icons.Filled.Opacity
        has("speed", "rate", "fps", "tempo") -> Icons.Filled.Speed
        has("angle", "rotat", "turn", "spin", "twist", "dir") -> Icons.Filled.RotateRight
        has("hue", "rainbow", "color", "colour", "tint", "palette", "saturat", "vibran") -> Icons.Filled.Palette
        has("bright", "exposure", "light", "glow", "shine", "gamma") -> Icons.Filled.Brightness6
        has("contrast") -> Icons.Filled.Contrast
        has("blur", "soft", "smooth", "feather", "smear") -> Icons.Filled.BlurOn
        has("size", "scale", "zoom", "radius", "width", "thick", "length") -> Icons.Filled.Straighten
        has("height") -> Icons.Filled.Height
        has("count", "number", "amount", "copies", "density", "bursts", "layers") -> Icons.Filled.Numbers
        has("wave", "wobble", "ripple", "jello", "spring", "bounce", "swing", "shake", "float", "wind", "drift", "jitter", "flicker") -> Icons.Filled.Waves
        has("noise", "grain", "random", "var", "scatter", "spread") -> Icons.Filled.Grain
        has("time", "delay", "hold", "pause", "life", "cycle", "loop", "fade", "duration") -> Icons.Filled.Timer
        has("gravity", "drop", "fall", "drag") -> Icons.Filled.SwapVert
        has("x", "y", "pos", "offset", "shift", "move", "pan", "distance", "margin", "gap", "spacing") -> Icons.Filled.OpenWith
        has("round", "corner", "edge", "outline", "border", "shadow") -> Icons.Filled.Circle
        else -> Icons.Filled.Tune
    }
}
