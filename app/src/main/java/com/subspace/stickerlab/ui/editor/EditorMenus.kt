package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.SportsBaseball
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Edit
import com.subspace.stickerlab.ui.common.EditorButton
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.ArrowDropDown
import com.subspace.stickerlab.ui.common.typeAboveKeyboard
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Transform
import com.subspace.stickerlab.ui.common.SegmentedToggles
import com.subspace.stickerlab.ui.common.SegmentedBar
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import com.subspace.stickerlab.ui.common.SettingBundle
import com.subspace.stickerlab.ui.common.SettingBundles
import com.subspace.stickerlab.ui.common.SettingPart
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FilterDrama
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FormatColorReset
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.ShutterSpeed
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsBasketball
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.BundleFilter
import com.subspace.stickerlab.data.BundleSettings
import com.subspace.stickerlab.data.BundleTarget
import com.subspace.stickerlab.data.Bundles
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.KeySettings
import com.subspace.stickerlab.data.EffectSpace
import com.subspace.stickerlab.data.MotionSpec
import com.subspace.stickerlab.data.MotionSpecs
import com.subspace.stickerlab.data.OUTPUT_SIZES
import com.subspace.stickerlab.data.EDITOR_SIZES
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.TimingLock
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.ui.common.CategoryHeader
import com.subspace.stickerlab.ui.common.ColorRow
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.LabTracks
import com.subspace.stickerlab.ui.common.LocalPropHost
import com.subspace.stickerlab.ui.common.SectionDivider
import com.subspace.stickerlab.ui.common.Tracks
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val DEF_KEY = KeySettings()
private val DEF_OUTPUT = OutputSettings()
private const val MIN_LENGTH_S = 0.2f
private const val MAX_LENGTH_S = 10f
/** Longest loop while the frame rate is unlocked (1200 frames at 10 fps). */
private const val MAX_FREE_LENGTH_S = 120f

/** The frame count as set, and what fitting it changes: "30 (+2)". */
internal fun framesText(o: OutputSettings): String = if (o.fitAdd == 0) "${o.frames}" else "%d (%+d)".format(o.ownFrames, o.fitAdd)

/** Frames per second of a GIF frame delay of [delayCs] (1/100 s): "20 fps", "16.7 fps". */
private fun fpsText(delayCs: Int): String {
    val fps = 100f / delayCs
    return if (100 % delayCs == 0) "%.0f fps".format(fps) else "%.1f fps".format(fps)
}

val KEY_COLORS = listOf(Color.White, Color.Black, Color(0xFF00FF00), Color(0xFF0000FF))
val PATTERN_COLORS = listOf(Color(0xFFFFD43B), Color(0xFFFF4D8D), Color(0xFF4DABF7), Color(0xFF51CF66), Color.White, Color.Black)
val TINT_COLORS = listOf(Color(0xFFFF2D55), Color(0xFFFFD43B), Color(0xFF4DABF7), Color(0xFF51CF66), Color(0xFFBE4BDB))
val MATTE_COLORS = listOf(Color.White, Color.Black, Color(0xFFE6DDD4), Color(0xFF0B141A))

/** Opens the color picker for the color at a property path. */
typealias ColorOpener = (title: String, path: String, swatches: List<Color>) -> Unit

/** Z offset from the parent: − / + step over 0 (negative = behind the parent, positive = in front). */
@Composable
internal fun ZOffsetRow(z: Int, parentName: String, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Z offset", fontSize = 12.sp)
            Text(
                if (z < 0) "${-z} behind \"$parentName\"" else "$z in front of \"$parentName\"",
                fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        MiniButton(Icons.Filled.Remove, "Further back") { onChange(if (z == 1) -1 else z - 1) }
        Text(if (z > 0) "+$z" else "$z", fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(32.dp), textAlign = TextAlign.Center)
        MiniButton(Icons.Filled.Add, "Further forward") { onChange(if (z == -1) 1 else z + 1) }
    }
}

@Composable
fun Hint(text: String) {
    Text(
        text, fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
    )
}

/** Shown in element tabs while nothing is selected. */
@Composable
fun NoElement() = Hint("Select an element in the Layers tab.")

/** Title row of a panel: what it edits, with an optional popup button (copy / paste / link). */
@Composable
fun PanelTitle(text: String, icon: ImageVector, menuPath: String? = null) {
    val host = LocalPropHost.current
    Row(Modifier.fillMaxWidth().height(30.dp).padding(start = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(6.dp))
        Text(text, Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (menuPath != null && host != null) MiniButton(Icons.Filled.MoreVert, "Copy / paste / link") { host.open(menuPath) }
    }
}

fun motionIcon(name: String): ImageVector = when (name) {
    "bones" -> Icons.Filled.Accessibility
    "own" -> Icons.Filled.Animation
    "path" -> Icons.Filled.Timeline
    "recorded" -> Icons.Filled.FiberManualRecord
    "bounce" -> Icons.Filled.SportsBasketball
    "squeeze" -> Icons.Filled.Compress
    "wobble", "shake" -> Icons.Filled.Vibration
    "spin" -> Icons.Filled.Rotate90DegreesCw
    "roll" -> Icons.AutoMirrored.Filled.RotateRight
    "pulse" -> Icons.Filled.Favorite
    "hover" -> Icons.Filled.FilterDrama
    "flip" -> Icons.Filled.Flip
    "punch" -> Icons.Filled.ZoomIn
    "dash" -> Icons.Filled.FastForward
    "orbit" -> Icons.Filled.Autorenew
    "lookAt" -> Icons.Filled.Visibility
    "swing" -> Icons.Filled.Notifications
    "jelly" -> Icons.Filled.Waves
    "figure8" -> Icons.Filled.AllInclusive
    "pop" -> Icons.Filled.BubbleChart
    "teleport" -> Icons.Filled.FlashOn
    "constrain", "leash" -> Icons.Filled.Link
    "eyeFollow" -> Icons.Filled.Visibility
    "orbitTarget" -> Icons.Filled.Autorenew
    "hangFrom" -> Icons.Filled.Notifications
    "stretchTo", "leanTo", "avoid", "attract", "proximity" -> Icons.Filled.MyLocation
    "depthFloat", "depthBounce", "depthShake" -> Icons.Filled.ZoomIn
    "depthFly", "depthTunnel" -> Icons.Filled.FastForward
    "depthOrbit" -> Icons.Filled.Autorenew
    "layerWave", "layerUnfold", "parallaxSway" -> Icons.Filled.Layers
    else -> Icons.Filled.Animation
}

private fun fxGet(fx: Fx, which: String, def: Float = 0f) = when (which) {
    "amount" -> fx.amount; "speed" -> fx.speed.toFloat(); "extra" -> fx.extra; else -> fx.v(which, def)
}
private fun fxSet(fx: Fx, which: String, v: Float) = when (which) {
    "amount" -> fx.copy(amount = v); "speed" -> fx.copy(speed = v.roundToInt()); "extra" -> fx.copy(extra = v); else -> fx.withP(which, v)
}

// ---- Motion ---------------------------------------------------------------------------------

/**
 * Motion of the selected element: who it moves (Target), what children get of it and what it
 * takes from its parent, and its motions as components (like effects): added from a preview
 * menu, applied top to bottom, each Additive (on top of the ones above) or Overwrite (replaces
 * them), each with its settings, speed curve and pivot.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MotionMenu(ui: EditorUi, vm: EditorViewModel, onPlace: (Placing) -> Unit, onTiming: (String) -> Unit = {}, onAdd: () -> Unit = {}, onBones: () -> Unit = {},
    /** Opens (or closes) the small variant of a motion's property panel ([MotionPropertyPopup]). */
    onPopup: (String, androidx.compose.ui.geometry.Rect?) -> Unit = { _, _ -> },
) {
    val el = ui.selected ?: return NoElement()
    if (el.kind == ElementKind.FOLDER) { Hint("Folders don't move. Drag the elements into an Empty (Layers) to animate them together."); return }
    if (el.kind == ElementKind.FAKE_TIME) { Hint("A Fake time container doesn't move: it turns the time of its content (Element tab › Fake time). Drag elements into an Empty to animate them together."); return }
    val m = el.motion
    val doc = ui.doc
    val comps = m.components()
    // what the motion moves (the camera and bundles have no target)
    if (el.kind != ElementKind.FX_BUNDLE && el.kind != ElementKind.CAMERA && el.kind != ElementKind.FAKE_MOTION) MotionTargetDropdown(el, doc, vm, Modifier.fillMaxWidth())
    // the same bar as the Effects tab: clipboard in one bracket, fold all in the middle, + and ⋮ at the right end
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        val host = LocalPropHost.current
        ButtonGroup(ACT_COPY) {
            GroupButton {
                com.subspace.stickerlab.ui.common.InfoButton(
                    when (el.kind) {
                        ElementKind.FX_BUNDLE -> "This motion is added to what the bundle reaches (see Element › FX Bundle)."
                        ElementKind.FAKE_MOTION -> "Felt, not shown: everything inside stays in place, but Jiggle, floppy bones, motion blur, " +
                            "trails and particles react as if this motion moved it."
                        ElementKind.CAMERA -> "Camera motion moves the camera, not the elements: the export (and the preview in Camera view, Layers) " +
                            "looks through it, so the scene moves the other way. Panels always fill the frame."
                        else -> motionTargetText(el)
                    } + "\n\nMotions combine, from the top down.",
                )
            }
            GroupButton { MiniButton(Icons.Filled.ContentCopy, "Copy all motion", enabled = comps.isNotEmpty(), tint = ACT_COPY) { vm.copy(Props.motionAll(el.id)) } }
            val latest = vm.clipboard.slots.collectAsState().value[com.subspace.stickerlab.data.ClipKind.MOTION]?.firstOrNull()
            GroupButton { MiniButton(androidx.compose.material.icons.Icons.Filled.ContentPaste, "Paste motion", enabled = latest != null, tint = ACT_COPY) { latest?.let { vm.paste(it, Props.motionAll(el.id)) } } }
        }
        Spacer(Modifier.weight(1f))
        // folds all cards, or unfolds them when all are folded already (as in the Effects tab)
        com.subspace.stickerlab.ui.common.Folds.Init()
        val cardKeys = comps.map { "mo/${el.id}/$it" }
        val anyOpen = cardKeys.any { com.subspace.stickerlab.ui.common.Folds.isOpen(it, default = false) }
        GroupButton {
            MiniButton(if (anyOpen) Icons.Filled.KeyboardDoubleArrowUp else Icons.Filled.KeyboardDoubleArrowDown, if (anyOpen) "Fold all motions" else "Unfold all motions", enabled = cardKeys.isNotEmpty()) {
                com.subspace.stickerlab.ui.common.setFolds(cardKeys, !anyOpen)
            }
        }
        Spacer(Modifier.weight(1f))
        ButtonGroup(ADD_GREEN) { GroupButton(44.dp, onClick = onAdd) { Icon(Icons.Filled.Add, "Add a motion", Modifier.size(20.dp), tint = ADD_GREEN) } }
        if (host != null) MiniButton(Icons.Filled.MoreVert, "${el.name.ifBlank { el.kind.label }}: all motion (copy / paste / link)") { host.open(Props.motionAll(el.id)) }
    }
    if (el.kind == ElementKind.PARTICLES) {
        SegmentedBar(
            listOf("Moves the whole system", "Every particle"),
            if (el.motionSpace == EffectSpace.PER_PARTICLE) 1 else 0,
        ) { i -> vm.editSel { it.copy(motionSpace = if (i == 1) EffectSpace.PER_PARTICLE else EffectSpace.SYSTEM) } }
    }
    MotionFamily(el, doc, vm)
    if (comps.isEmpty()) Hint("No motion yet: tap Add motion and pick one from the previews. Motions combine, from the top down.")
    // Bones (floppiness) live with the motion: a row that leads to their own tab
    el.mods.firstOrNull { it.type == com.subspace.stickerlab.data.EffectType.BEND }?.let { b ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 3.dp).height(40.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (b.on) 0.8f else 0.35f))
                .clickable(onClick = onBones).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Accessibility, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer)
            Spacer(Modifier.width(8.dp))
            Text(
                "Bones: ${el.boneSystem.bones.size} bones" + if (b.on) "" else " (off)", Modifier.weight(1f), fontSize = 13.sp,
                fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            EditorButton("Edit bones", Icons.Filled.Edit) { vm.openBoneEditor(el.id) }
        }
    }
    val cards = remember(el.id) { CardDrag() }
    comps.forEachIndexed { i, name ->
        androidx.compose.runtime.key(name) {
            DragCard(
                cards, name, el.id, comps, vm, canTake = { vm.canTakeMotion(it, name) },
                onSwap = { down -> vm.moveMotion(name, up = !down, live = true) },
                onDrop = { to -> if (to != null) vm.moveMotionToElement(el.id, name, to) else vm.commit() },
            ) { handle ->
                MotionCard(name, i, comps.size, el, doc, vm, ui.placing, onPlace, onTiming, handle, { onPopup(name, it) })
            }
        }
    }
    if (comps.isNotEmpty()) Hint(
        "Applied from the top down. Additive = on top of the motions above; Overwrite = replaces them. Every motion " +
            "repeats a whole number of times per loop, so the GIF loops seamlessly.",
    )
}

/** What children get of this element's motion, and what it takes from its parent's. */
@Composable
private fun MotionFamily(el: Element, doc: AnimDoc, vm: EditorViewModel) {
    val m = el.motion
    val hasChildren = doc.elements.any { doc.spaceParent(it)?.id == el.id }
    if (hasChildren && el.motionTarget == com.subspace.stickerlab.data.MotionTarget.WITH_CHILDREN) {
        PartsRow("Children get its", m.passToChildren) { p -> vm.editSel { it.copy(motion = it.motion.copy(passToChildren = p)) } }
    }
    val parent = doc.spaceParent(el)
    if (parent != null && parent.passesMotion) {
        PartsRow("Takes from \"${parent.name.ifBlank { parent.kind.label }}\"", m.fromParent) { p -> vm.editSel { it.copy(motion = it.motion.copy(fromParent = p)) } }
    }
}

/** Move / Rotate / Scale switches of a motion that is passed on or taken over. */
@Composable
private fun PartsRow(label: String, parts: com.subspace.stickerlab.data.MotionParts, onChange: (com.subspace.stickerlab.data.MotionParts) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(start = 4.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        SegmentedToggles(
            listOf("Move", "Rotate", "Scale"), listOf(parts.move, parts.rotate, parts.scale),
        ) { i, v ->
            onChange(when (i) { 0 -> parts.copy(move = v); 1 -> parts.copy(rotate = v); else -> parts.copy(scale = v) })
        }
    }
}

/** A motion's name as the menus show it (for the add menus' Test split). */
internal fun motionTitle(name: String) = motionLabel(name)

internal fun motionLabel(name: String) = when (name) {
    "bones" -> "Bones"
    "path" -> "Linear Path"
    "recorded" -> "Recorded"
    else -> MotionSpecs.spec(name)?.label ?: name
}

/** A motion's Additive / Overwrite on its bar: a plus, or the layers above struck out. A tap switches. */
@Composable
internal fun MotionBlendIcon(over: Boolean, size: androidx.compose.ui.unit.Dp, onChange: (Boolean) -> Unit) = Icon(
    if (over) Icons.Filled.LayersClear else Icons.Filled.Add, if (over) "Overwrite: replaces the motions above" else "Additive: on top of the motions above",
    Modifier.size(size).clip(CircleShape).background(if (over) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer)
        .clickable { onChange(!over) }.padding(size / 6),
    tint = if (over) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
)

/** The add-motion menu's switches for what a new motion may change: position, rotation, scale (off: grey and crossed out). */
@Composable
internal fun MotionPartToggles(parts: com.subspace.stickerlab.data.MotionParts, onChange: (com.subspace.stickerlab.data.MotionParts) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
    @Composable
    fun part(name: String, icon: ImageVector, color: androidx.compose.ui.graphics.Color, on: Boolean, set: (Boolean) -> Unit) = Icon(
        icon, if (on) "$name on: new motions change it" else "$name off: new motions leave it alone",
        Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = if (on) 0.2f else 0f))
            .border(1.dp, if (on) color.copy(alpha = 0.8f) else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
            .clickable { set(!on) }.padding(6.dp)
            .drawWithContent {
                drawContent()
                if (!on) drawLine(color, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, 0f), 1.5.dp.toPx())
            },
        tint = if (on) color else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
    )
    part("Position", Icons.Filled.OpenWith, androidx.compose.ui.graphics.Color(0xFF2F7DE1), parts.move) { onChange(parts.copy(move = it)) }
    part("Rotation", Icons.Filled.Rotate90DegreesCw, androidx.compose.ui.graphics.Color(0xFFE08A1E), parts.rotate) { onChange(parts.copy(rotate = it)) }
    part("Scale", Icons.Filled.PhotoSizeSelectLarge, androidx.compose.ui.graphics.Color(0xFF2FA35B), parts.scale) { onChange(parts.copy(scale = it)) }
}

/** A motion's Additive / Overwrite in its settings, with its name. */
@Composable
internal fun MotionBlendToggle(over: Boolean, onChange: (Boolean) -> Unit) =
    CompactToggle(if (over) "Overwrite (replaces the motions above)" else "Additive (on top of the motions above)", over, if (over) Icons.Filled.LayersClear else Icons.Filled.Add, onChange = onChange)

/** One motion component: title, order, blend, on / off, remove; its settings when open. */
@Composable
private fun MotionCard(
    name: String, index: Int, count: Int, el: Element, doc: AnimDoc, vm: EditorViewModel,
    placing: Placing?, onPlace: (Placing) -> Unit, onTiming: (String) -> Unit, dragHandle: Modifier = Modifier,
    onPopup: (androidx.compose.ui.geometry.Rect?) -> Unit = {},
) {
    val m = el.motion
    val on = when (name) { "path" -> m.path.on; "recorded" -> m.recorded.on; else -> m.fx(name).on }
    val blend = m.blendOf(name)
    com.subspace.stickerlab.ui.common.Folds.Init()
    val foldKey = "mo/${el.id}/$name"
    val open = com.subspace.stickerlab.ui.common.Folds.isOpen(foldKey, default = false)
    val toggle = { com.subspace.stickerlab.ui.common.Folds.set(foldKey, !open) }
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (on) 0.55f else 0.25f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        // what the bar shows (chosen in the motions' menus)
        val bar = vm.appPrefs.settings.collectAsState().value
        Row(Modifier.fillMaxWidth().height(38.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.DragIndicator, "Drag to reorder",
                dragHandle.size(width = 24.dp, height = 38.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
            Icon(
                if (open) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).clickable { toggle() },
            )
            // the element with this motion, playing
            if (bar.shows(com.subspace.stickerlab.data.MotionBarItem.FRAMES)) MotionHeaderPreview(doc, el.id, name, motionLabel(name), bar, vm, Modifier.padding(end = 5.dp))
            Icon(motionIcon(name), null, Modifier.size(16.dp), tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Text(
                "${index + 1}. ${motionLabel(name)}", Modifier.weight(1f).clickable { toggle() },
                fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            // how strong it is: its main setting
            val amount = if (bar.shows(com.subspace.stickerlab.data.MotionBarItem.AMOUNT)) MotionSpecs.spec(name)?.main?.takeIf { it.kind == ParamKind.FLOAT || it.kind == ParamKind.INT } else null
            if (amount != null) {
                val set = { f: Fx, live: Boolean -> vm.editSel(live) { it.copy(motion = it.motion.withFx(name, f)) } }
                com.subspace.stickerlab.ui.common.MiniSlider(
                    amount.label, fxGet(m.fx(name), amount.key, amount.default), amount.min..amount.max, amount.default,
                    { v -> set(fxSet(m.fx(name), amount.key, v), true) }, vm::commit, null, { v -> (amount.format ?: "%.2f").format(v) },
                    Props.motion(el.id, name, amount.key), Modifier.weight(0.8f).padding(horizontal = 5.dp).height(30.dp), track = trackOf(amount.track),
                )
            }
            // Additive / Overwrite: tap to switch (with its name in the settings below)
            val over = blend == com.subspace.stickerlab.data.MotionBlend.OVERWRITE
            if (bar.shows(com.subspace.stickerlab.data.MotionBarItem.BLEND)) MotionBlendIcon(over, 24.dp) { v -> vm.setMotionBlend(name, if (v) com.subspace.stickerlab.data.MotionBlend.OVERWRITE else com.subspace.stickerlab.data.MotionBlend.ADD) }
            if (bar.shows(com.subspace.stickerlab.data.MotionBarItem.ARROWS)) {
                MiniButton(Icons.Filled.ArrowUpward, "Earlier (hold: first)", enabled = index > 0, onLongClick = { vm.moveMotionToEnd(name, up = true) }) { vm.moveMotion(name, up = true) }
                MiniButton(Icons.Filled.ArrowDownward, "Later (hold: last)", enabled = index < count - 1, onLongClick = { vm.moveMotionToEnd(name, up = false) }) { vm.moveMotion(name, up = false) }
            }
            if (bar.shows(com.subspace.stickerlab.data.MotionBarItem.SWITCH)) androidx.compose.material3.Switch(on, { vm.switchMotion(name, it) }, Modifier.size(width = 36.dp, height = 26.dp).wrapContentSize(unbounded = true).scale(0.65f).height(32.dp))
            if (bar.shows(com.subspace.stickerlab.data.MotionBarItem.DELETE)) MiniButton(Icons.Filled.Delete, "Remove") { vm.removeMotion(name) }
            LocalPropHost.current?.let { h ->
                val at = remember { ButtonPlace() }
                Box(at.mark) { MiniButton(Icons.Filled.MoreHoriz, "Copy / paste this motion (hold: the whole panel)", onLongClick = { h.open(Props.motionFx(el.id, name)) }) { onPopup(at.now()) } }
            }
        }
        if (open) Column(Modifier.padding(start = 4.dp, bottom = 4.dp)) {
            MotionBlendToggle(blend == com.subspace.stickerlab.data.MotionBlend.OVERWRITE) { v -> vm.setMotionBlend(name, if (v) com.subspace.stickerlab.data.MotionBlend.OVERWRITE else com.subspace.stickerlab.data.MotionBlend.ADD) }
            when (name) {
                "path" -> LinearPathSection(el, vm, placing, onTiming, showToggle = false)
                "recorded" -> RecordedSection(el, vm, placing, onTiming, showToggle = false)
                else -> MotionSpecs.spec(name)?.let { spec -> FxSettings(spec, el, doc, vm, onPlace, onTiming) }
            }
        }
    }
}

/** Settings of a standard motion: its sliders, speed curve and pivot. */
@Composable
internal fun ColumnScope.FxSettings(
    spec: MotionSpec, el: Element, doc: AnimDoc, vm: EditorViewModel, onPlace: (Placing) -> Unit, onTiming: (String) -> Unit,
    /** A motion being tried in the add menu: changes are live only (no undo step); keeping it makes the one undo step. */
    trial: Boolean = false,
    /** The sliders in this many columns (the Test split under the preview: 2). */
    columns: Int = 1,
) {
    val fx = el.motion.fx(spec.name)
    val set: (Fx, Boolean) -> Unit = { f, live ->
        if (trial) vm.update { d -> d.updateElement(el.id) { it.copy(motion = it.motion.withFx(spec.name, f)) } }
        else vm.editSel(live) { it.copy(motion = it.motion.withFx(spec.name, f)) }
    }
    val commit: () -> Unit = { if (!trial) vm.commit() }
    val constrain = spec.name == "constrain"
    // motions that react to a target: "Target" instead of "Pivot"; those without cycles have no timing
    val lookAt = spec.name in com.subspace.stickerlab.data.MoreMotionSpecs.TARGETED
    val untimed = spec.name in com.subspace.stickerlab.data.MoreMotionSpecs.UNTIMED
    val sliders: @Composable ColumnScope.() -> Unit = {
        InColumns(columns, (listOf(spec.main) + spec.subs + com.subspace.stickerlab.data.MoreMotionSpecs.ADDED[spec.name].orEmpty()).map<com.subspace.stickerlab.data.ParamSpec, @Composable () -> Unit> { p -> {
            if (p.kind == ParamKind.CHOICE || p.kind == ParamKind.BOOL || p.track == com.subspace.stickerlab.data.TrackHint.ANGLE && p.key != "amount") {
                ParamControl(p, fxGet(fx, p.key, p.default), { v -> set(fxSet(fx, p.key, v), true) }, commit, Props.motion(el.id, spec.name, p.key))
            } else CompactSlider(
                p.label, fxGet(fx, p.key, p.default), p.min..p.max, p.default,
                { v -> set(fxSet(fx, p.key, v), true) }, commit, p.format ?: "%.2f",
                icon = if (p.key == "speed") Icons.Filled.Speed else null, track = trackOf(p.track),
                propPath = Props.motion(el.id, spec.name, p.key),
            )
        } })
        // quick settings: change amount / speed in one tap
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Quick:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            com.subspace.stickerlab.data.MoreMotionSpecs.PRESETS.forEach { (label, change) ->
                androidx.compose.material3.TextButton(onClick = { set(change(fx), false) }, modifier = Modifier.height(30.dp)) { Text(label, fontSize = 11.sp) }
            }
        }
    }
    // Look at / Constrain have no cycles: nothing for a speed curve to shape
    val timingRows: @Composable ColumnScope.() -> Unit = {
        TimingRow(fx.timing) { onTiming(spec.name) }
        TimeOffsetRow(fx.offset, { v -> set(fx.copy(offset = v), true) }, commit, Props.motion(el.id, spec.name, "offset"), clipOf(fx))
    }
    val constrainRows: @Composable ColumnScope.() -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalButton(onClick = { vm.setConstrainOffset(el.id) }, enabled = fx.anchor.mode != com.subspace.stickerlab.data.AnchorMode.DEFAULT, modifier = Modifier.height(32.dp)) {
                Icon(Icons.Filled.MyLocation, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Keep offset from this frame", fontSize = 12.sp)
            }
            if (fx.refSet) androidx.compose.material3.TextButton(onClick = { set(fx.copy(refSet = false), false) }) { Text("Snap onto target", fontSize = 12.sp) }
        }
        Hint(
            if (fx.refSet) "Keeps the distance to the target it had at the frame you set it on, and follows the target's movement from there."
            else "Sits on the target point. Go to a frame, place the element, then tap \"Keep offset from this frame\" to keep its distance instead.",
        )
    }
    // time window, stop-motion, fade over the loop
    val gen = com.subspace.stickerlab.data.MoreMotionSpecs.GENERIC
    val timeWindow: @Composable ColumnScope.() -> Unit = {
        val boxes = com.subspace.stickerlab.ui.common.LocalBubbles.current
        // start and end: two handles of one slider, which also shows what the other two do
        if (boxes) MotionWindow(
            fx, Props.motion(el.id, spec.name, "win0"), Props.motion(el.id, spec.name, "win1"), { a, b -> set(fx.withP("win0", a).withP("win1", b), true) }, commit,
        )
        InColumns(columns, gen.filter { !boxes || it.key != "win0" && it.key != "win1" }.map<com.subspace.stickerlab.data.ParamSpec, @Composable () -> Unit> { p -> { ParamControl(p, fx.v(p.key, p.default), { v -> set(fx.withP(p.key, v), true) }, commit, Props.motion(el.id, spec.name, p.key)) } })
        if (!boxes) Hint("Starts at / Ends at: the motion runs only in that part of the loop and rests outside it. Stop-motion holds each pose (choppy, hand-made look). Fade: the motion fades out toward the loop's ends.")
    }
    // how much of the motion's move / turn / scale is used
    val weights: @Composable ColumnScope.() -> Unit = {
        InColumns(columns, MotionSpecs.WEIGHTS.map<com.subspace.stickerlab.data.ParamSpec, @Composable () -> Unit> { p -> {
            val v = when (p.key) { "wMove" -> fx.wMove; "wRotate" -> fx.wRotate; else -> fx.wScale }
            CompactSlider(
                p.label, v, p.min..p.max, p.default,
                { x -> set(when (p.key) { "wMove" -> fx.copy(wMove = x); "wRotate" -> fx.copy(wRotate = x); else -> fx.copy(wScale = x) }, true) },
                commit, p.format ?: "%.2f", track = trackOf(p.track), propPath = Props.motion(el.id, spec.name, p.key),
            )
        } })
        Hint("How much of this motion's position change, rotation and scaling (also squash and lean) is used: 0 = none, 1 = as it is, 2 = double.")
    }
    val anchorPath = Props.motionAnchor(el.id, spec.name)
    val host = LocalPropHost.current
    val custom = fx.anchor.mode != com.subspace.stickerlab.data.AnchorMode.DEFAULT
    val word = if (lookAt) "Target" else "Pivot"
    val pivotHints: @Composable ColumnScope.() -> Unit = {
        if (spec.name == "depthOrbit" && !custom) Hint("Pick an anchor on another element below to circle that element: it passes behind it and in front of it. Without one it circles its own place.")
        if (constrain && !custom) Hint("Pick the target below: a named anchor (e.g. on another element) or an own point. The element follows it.")
        if (spec.name == "lookAt" && !custom) Hint("Pick the target below: a named anchor (e.g. on another element) or an own point. Its top faces the target; Turn offset turns it further.")
        if (spec.name in com.subspace.stickerlab.data.MoreMotionSpecs.TARGET_NAMES && !custom) {
            Hint("Pick the target below: a named anchor (e.g. on another element, or one that moves) or an own point. Without a target this motion does nothing.")
        }
    }
    val pivot: @Composable ColumnScope.() -> Unit = {
        AnchorRow(
            word, fx.anchor, if (el.pivot.on && !lookAt) "element anchor" else spec.pivot, doc.anchors, anchorPath,
            onChange = { r -> set(fx.copy(anchor = r), false) },
            onPlace = { onPlace(Placing(Placing.Kind.EFFECT_ANCHOR, anchorPath, "${spec.label} pivot")) },
            onNewAnchor = {
                val id = vm.addAnchor("${spec.label} pivot", scene = false)
                vm.edit { d -> Props.setAnchorRef(d, anchorPath, fx.anchor.copy(mode = com.subspace.stickerlab.data.AnchorMode.NAMED, anchorId = id)) }
            },
            onEffectMenu = host?.let { h -> { h.open(Props.motionFx(el.id, spec.name)) } },
        )
    }
    if (com.subspace.stickerlab.ui.common.LocalBundleTabs.current) {
        // container layout: the settings in bundles behind category buttons on top of them
        SettingBundles(
            "motab/${spec.name}",
            listOf(
                SettingBundle("Settings", Icons.Filled.Tune, listOf(SettingPart("mbox/settings", "Settings", content = sliders))),
                SettingBundle(
                    "Timing", Icons.Filled.Schedule,
                    if (untimed) emptyList() else listOf(SettingPart("mbox/timing", "Timing", tint = GROUP_MOTION, content = timingRows), SettingPart("mbox/time", "Time window", short = "Window", tint = GROUP_MOTION, content = timeWindow)),
                ),
                SettingBundle(
                    "$word · Mix", Icons.Filled.MyLocation,
                    listOf(
                        SettingPart("mbox/pivot", word, tint = GROUP_PLACE) { pivotHints(); pivot(); if (constrain) constrainRows() },
                        SettingPart("mbox/weights", "Applied", content = weights),
                    ),
                ),
            ),
        )
        return
    }
    // foldout layout
    sliders()
    if (!untimed) timingRows()
    if (constrain) constrainRows()
    if (!untimed) {
        val changed = gen.any { g -> fx.v(g.key, g.default) != g.default }
        Foldout("mtime", "Time: " + if (changed) "changed" else "whole loop, smooth", Icons.Filled.Speed, defaultOpen = false, content = timeWindow)
    }
    val weighted = !fx.fullWeights
    Foldout(
        "mweights",
        "Applied: " + if (weighted) "move %.0f%% · turn %.0f%% · scale %.0f%%".format(fx.wMove * 100, fx.wRotate * 100, fx.wScale * 100) else "all",
        Icons.Filled.Tune, defaultOpen = false, content = weights,
    )
    pivotHints()
    Foldout(
        "mpivot/${el.id}/${spec.name}",
        word + if (custom) " (set)" else ": " + if (el.pivot.on && !lookAt) "element anchor" else spec.pivot,
        Icons.Filled.MyLocation, defaultOpen = lookAt, content = pivot,
    )
}

/** The add-motion menu's tabs, over its list: the motions, and the special ones (follow, aim, paths, bones). */
@Composable
fun MotionTabIcons(tab: Int, onTab: (Int) -> Unit) = MenuTabIcons(
    listOf(
        Triple(com.subspace.stickerlab.data.MotionTab.MOTIONS, Icons.Filled.Animation, "Motions"),
        Triple(com.subspace.stickerlab.data.MotionTab.SPECIAL, Icons.Filled.Star, "Special: follow, aim, paths, bones"),
    ),
    tab, onTab = onTab,
)

/**
 * The motions to add (of menu tab [tab]), each with a live preview on the selected image (one of
 * each kind), [columns] per row. Tap = add; hold = try it on the element ([onTry], marked [tried]);
 * tap the tried one = keep it.
 */
@Composable
fun AddMotionGrid(
    previews: Map<String, com.subspace.stickerlab.anim.FrameStrip>,
    added: Set<String>,
    columns: Int = 4,
    nav: PickerNav? = null,
    tried: String? = null,
    tab: Int = com.subspace.stickerlab.data.MotionTab.MOTIONS,
    /** The page of that tab shown ([MotionPageBar]; null = its first): only its categories are listed. */
    page: com.subspace.stickerlab.data.MotionPage? = null,
    /** The All chip of the sub navbar is on: every page's categories of the tab. */
    allPages: Boolean = false,
    /** Motions left out: they would do nothing here. */
    hidden: Set<String> = emptySet(),
    /** Search text: not blank = the matches of both tabs (by name, category or page). */
    query: String = "",
    onTry: ((String) -> Unit)? = null,
    onPick: (String) -> Unit,
) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(90); tick++ } }
    val q = query.trim().lowercase()
    val cats = com.subspace.stickerlab.data.MotionCategories.all.let { l -> if (hidden.isEmpty()) l else l.map { it.copy(names = it.names - hidden) }.filter { it.names.isNotEmpty() } }
    val marks = LocalFavorites.current
    val found = if (q.isEmpty()) {
        val pg = shownMotionPage(tab, page)
        cats.filter { if (allPages) it.tab == tab else it.page == pg }.map { c -> Triple(c.label, motionCatIcon(c.label), c.names) }
    } else {
        // a match's category with its page, so it can be found again without searching
        val rank = remember(q) { MenuIndex.motions.find(q) }
        com.subspace.stickerlab.data.SearchWords.sort(cats.map { it to it.names }) { c, n -> rank(MenuIndex.motionKey(c, n)) }.first
            .map { (c, l) -> Triple("${c.page.label} › ${c.label}", motionCatIcon(c.label), l) }
    }
    // "Favorites first": the tab's favorites (searching: the matches') in a section over the others
    val favs = if (!marks.first) emptyList() else (if (q.isEmpty()) cats.filter { it.tab == tab }.flatMap { it.names } else found.flatMap { it.third })
        .filter { com.subspace.stickerlab.data.Favorites.motion(it) in marks }.distinct()
    val groups = if (favs.isEmpty()) found
    else listOf(Triple(FAVORITES_TITLE, Icons.Filled.Star, favs)) + found.map { (a, b, l) -> Triple(a, b, l - favs.toSet()) }.filter { it.third.isNotEmpty() }
    if (q.isNotEmpty() && groups.isEmpty()) Hint("Nothing called \"${query.trim()}\".")
    if (nav != null) androidx.compose.runtime.SideEffect { nav.groups = groups.map { it.first to it.second } }
    groups.forEachIndexed { i, (group, _, names) ->
        PickerSection(i, group, nav) { ColumnGrid(names, columns) { n ->
            val have = n in added
            PickerTile(
                motionLabel(n) + if (have) " ✓" else "", favorite = com.subspace.stickerlab.data.Favorites.motion(n) in marks, preview = n == tried, dim = have, picture = Color(0xFF2E2E38),
                // tap = try it (tap it again = keep it); Bones can't be tried; holding does nothing
                onClick = when { have -> null; n == tried || n == "bones" || onTry == null -> ({ onPick(n) }); else -> ({ onTry(n) }) },
                onHold = null,
            ) {
                val frames = previews[n]
                if (frames == null) Icon(motionIcon(n), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.5f))
                else androidx.compose.foundation.Image(frames[tick % 12 * frames.size / 12], motionLabel(n), Modifier.fillMaxSize().alpha(if (have) 0.4f else 1f))
            }
        } }
    }
    if (q.isEmpty() && tab == com.subspace.stickerlab.data.MotionTab.SPECIAL) {
        Hint("Special: not motions of their own. Look at, Constrain, Eyes follow, Shy away, Circle target and the others react to a target (an anchor), Path and Recorded move along a drawn or recorded path, Bones make the element floppy.")
    }
    Hint("Each kind can be added once; ✓ = already added. Tap one to try it on the element (orange); tap it again or ✓ to keep it, X to drop it.")
}

/** The page of the motion menu's tab [tab] shown: [picked] if it is on that tab, else its first. */
fun shownMotionPage(tab: Int, picked: com.subspace.stickerlab.data.MotionPage?): com.subspace.stickerlab.data.MotionPage =
    picked?.takeIf { it.tab == tab } ?: com.subspace.stickerlab.data.MotionPage.of(tab).first()

/** The add-motion menu's sub navbar (as [FxPageBar]): All, then the pages of [tab]. */
@Composable
fun MotionPageBar(
    tab: Int, shown: com.subspace.stickerlab.data.MotionPage, all: Boolean, onAll: () -> Unit,
    onPage: (com.subspace.stickerlab.data.MotionPage) -> Unit,
) {
    val pages = com.subspace.stickerlab.data.MotionPage.of(tab)
    MenuPageBar(pages.map { it.short }, pages.indexOf(shown), all, onAll) { onPage(pages[it]) }
}

/** The jump strip's icon of a motion category ([com.subspace.stickerlab.data.MotionCategories]). */
private fun motionCatIcon(label: String): ImageVector = when (label) {
    "Bounce & squash" -> Icons.Filled.Compress
    "Pulse & pop" -> Icons.Filled.Favorite
    "Shake & jitter" -> Icons.Filled.Vibration
    "Spin & flip" -> Icons.Filled.Autorenew
    "Swing & rock" -> Icons.Filled.Notifications
    "Sway & lean" -> Icons.Filled.Waves
    "Hops & jumps" -> Icons.Filled.KeyboardDoubleArrowUp
    "Launch & throw" -> Icons.Filled.NorthEast
    "Drops & falls" -> Icons.Filled.ArrowDownward
    "Loops & orbits" -> Icons.Filled.AllInclusive
    "Wander & bounce off" -> Icons.Filled.Gesture
    "Enter & exit" -> Icons.Filled.FastForward
    "Float & hover" -> Icons.Filled.BubbleChart
    "Fly & flutter" -> Icons.Filled.Air
    "Nods & greetings" -> Icons.Filled.EmojiEmotions
    "Happy & silly" -> Icons.Filled.Star
    "Tired & sad" -> Icons.Filled.FilterDrama
    "Scared & angry" -> Icons.Filled.FlashOn
    "Dance" -> Icons.Filled.MusicNote
    "Walk & sneak" -> Icons.Filled.Route
    "Fight & sport" -> Icons.Filled.SportsBasketball
    "Follow & aim" -> Icons.Filled.MyLocation
    "React to a target" -> Icons.Filled.CenterFocusStrong
    "Around a target" -> Icons.Filled.Autorenew
    "Near & far" -> Icons.Filled.ZoomIn
    "Through depth" -> Icons.Filled.FastForward
    "Whole scene" -> Icons.Filled.Layers
    "Drawn paths" -> Icons.Filled.Timeline
    "Bones" -> Icons.Filled.Accessibility
    else -> Icons.Filled.MoreHoriz
}

// ---- Transform and Image tabs -------------------------------------------------------------

/** A titled section that opens and closes by tapping its title. */
@Composable
fun Foldout(key: String, title: String, icon: ImageVector, defaultOpen: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    com.subspace.stickerlab.ui.common.Folds.Init()
    val open = com.subspace.stickerlab.ui.common.Folds.isOpen(key, defaultOpen)
    // header and content share one outlined box, so what belongs to the button is clear
    val frame = RoundedCornerShape(8.dp)
    Column(
        Modifier.fillMaxWidth().padding(top = 4.dp).clip(frame)
            .border(1.dp, if (open) MaterialTheme.colorScheme.outline.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant, frame),
    ) {
    Row(
        Modifier.fillMaxWidth().height(36.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .clickable { com.subspace.stickerlab.ui.common.Folds.set(key, !open) }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(title, Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, if (open) "Close" else "Open", Modifier.size(20.dp))
    }
    if (open) com.subspace.stickerlab.ui.common.PackedColumn(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 4.dp), content = content)
    }
}

/** What a transform tool does on the preview. */
fun transformHint(k: Placing.Kind): String = when (k) {
    Placing.Kind.ELEMENT_FREE -> "Free: drag to move, pinch with two fingers to scale and turn."
    Placing.Kind.ELEMENT_ROTATE -> "Rotate: drag around the element's center to turn it."
    Placing.Kind.ELEMENT_SCALE -> "Scale: drag away from the center = bigger, toward it = smaller."
    else -> "Move: the element goes where your finger is."
}

/** The transform box (no tool on): see [TransformBox.kt][BoxMark]. */
val TRANSFORM_BOX_ICON = Icons.Filled.CropFree

/** The transform tools: name and icon. */
val TRANSFORM_TOOLS = listOf(
    Triple(Placing.Kind.ELEMENT_FREE, "Free", Icons.Filled.Transform),
    Triple(Placing.Kind.ELEMENT, "Move", Icons.Filled.OpenWith),
    Triple(Placing.Kind.ELEMENT_ROTATE, "Rotate", Icons.Filled.Rotate90DegreesCw),
    Triple(Placing.Kind.ELEMENT_SCALE, "Scale", Icons.Filled.PhotoSizeSelectLarge),
)


/** Transform, Order and Blending ([part]) in the Element tab, and its Anchor ([onHooked]: the element was hooked onto an anchor, its motion is the next to set): where the element sits (X / Y, scale, rotation), edited by sliders or on the preview. */
@Composable
internal fun TransformMenu(
    ui: EditorUi, vm: EditorViewModel, onPlace: (Placing?) -> Unit, onHooked: () -> Unit = {},
    /** The Element tab's view shown: [ELEMENT_RENDERING], [ELEMENT_OWN] ([middle]) or [ELEMENT_ANCHOR]. */
    page: Int = ELEMENT_RENDERING,
    /** Which part of [ELEMENT_RENDERING]. */
    part: RenderPage = RenderPage.TRANSFORM,
    middle: @Composable () -> Unit = {},
) {
    val el = ui.selected ?: return NoElement()
    val doc = ui.doc
    val parent = doc.element(el.parentId)
    val space = doc.spaceParent(el)
    if (page == ELEMENT_OWN) {
        // (these have no Transform to say it in)
        if (el.kind == ElementKind.BACKGROUND) Hint("A panel always fills the whole frame: it has no position. It starts empty: give it its look with effects (Effects tab › Backgrounds).")
        else if (el.kind.folderLike) Hint(
            "A folder only organizes: it has no position of its own; its content keeps the coordinate system of " +
                (space?.let { "\"${it.name}\"" } ?: "the frame") + ". To move things together, use an Empty instead (drag the elements onto it in Layers).",
        )
        middle(); return
    }
    if (page == ELEMENT_RENDERING && part != RenderPage.TRANSFORM) return RenderMenu(el, doc, vm, part)
    if (page == ELEMENT_ANCHOR) {
        Foldout("pivot", "Anchor" + if (el.pivot.on) " (own)" else "", Icons.Filled.MyLocation) {
            HookRow(el, doc, vm, onHooked)
            PivotSection(el, ui, vm, onPlace)
        }
        return
    }
    if (el.kind != ElementKind.BACKGROUND && !el.kind.folderLike) {
        Foldout("transform", "Transform", Icons.Filled.OpenWith) {
            val active = ui.placing?.takeIf { it.id == el.id && it.kind.isElement }?.kind
            Hint(if (active == null) "Transform on the paused preview: drag the box to move it, its top handle to turn it, a corner to scale it, a side to stretch it. The tool bar at the top left has the other tools (Free, Move, Rotate, Scale; tap the lit one again for the box)." else transformHint(active))
            // two columns (X, Y | Scale X, Scale Y), then Scale and Rotation in a row of their own
            val cell: @Composable (String) -> Unit = { k ->
                Props.transformSpecs.firstOrNull { it.key == k }?.let { spec ->
                    val path = Props.transform(el.id, spec.key)
                    ParamControl(spec, Props.number(doc, path) ?: spec.default, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) { cell("x"); cell("y") }
                Column(Modifier.weight(1f)) { cell("scaleX"); cell("scaleY") }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { cell("rotation") }
                Box(Modifier.weight(1f)) { cell("scale") }
            }
        }
    }
    if (parent != null && space != null && !el.kind.folderLike) {
        Foldout("parent", "Parent: ${parent.name.ifBlank { parent.kind.label }}", Icons.Filled.Layers) {
            if (space != null && !el.kind.folderLike) {
                Hint(
                    "Lives in the coordinate system of \"${space.name}\"" + (if (parent.id != space.id) " (through folder \"${parent.name}\")" else "") +
                        ": X / Y are relative to it (0.5 / 0.5 = on its origin); it follows its position, rotation and scale as switched here. " +
                        if (space.passesMotion) "Its motion moves this element too (its Motion › Target)." else "Its motion only moves itself (its Motion › Target).",
                )
                val tr = el.transform
                FollowRow(tr.followMove, tr.followScale, tr.followRotate, "Follows its") { mv, sc, rt ->
                    vm.editSel { it.copy(transform = it.transform.copy(followMove = mv, followScale = sc, followRotate = rt)) }
                }
            }
        }
    }
}

/** The Element tab's views ([TransformMenu]). */
const val ELEMENT_RENDERING = 0
const val ELEMENT_OWN = 1
const val ELEMENT_ANCHOR = 2

private val TRANSFORM_ORDER = listOf("x", "y", "scaleX", "scaleY", "scale", "rotation")
private val TRANSFORM_KEYS = setOf("x", "y", "scale", "scaleX", "scaleY", "rotation")

/** What hooking onto an anchor can do: the motions that hold on to a target first, then those that only react to it. */
private val HOOKS = listOf("constrain", "leash", "hangFrom", "stretchTo", "lookAt", "leanTo", "eyeFollow", "orbitTarget", "attract", "avoid", "proximity")

/**
 * Hooks [el] onto an anchor of the scene: how (one of the motions with a target, [HOOKS]) and which
 * anchor. Picking the anchor adds the motion with that target ([onHooked] then shows it in the Motion tab).
 */
@Composable
private fun HookRow(el: Element, doc: AnimDoc, vm: EditorViewModel, onHooked: () -> Unit) {
    var how by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("constrain") }
    var pickHow by remember { mutableStateOf(false) }
    var pickAnchor by remember { mutableStateOf(false) }
    fun label(n: String) = com.subspace.stickerlab.data.MotionSpecs.spec(n)?.label ?: n
    @Composable
    fun drop(text: String, icon: ImageVector, onClick: () -> Unit) {
        val c = MaterialTheme.colorScheme
        Row(
            Modifier.fillMaxWidth().height(32.dp).clip(RoundedCornerShape(8.dp)).background(c.secondaryContainer).clickable(onClick = onClick).padding(start = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, Modifier.size(15.dp), tint = c.onSecondaryContainer)
            Text(text, Modifier.weight(1f).padding(start = 5.dp), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = c.onSecondaryContainer)
            Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp), tint = c.onSecondaryContainer)
        }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.weight(1f)) {
            drop(label(how), Icons.Filled.Link) { pickHow = true }
            DropdownMenu(pickHow, { pickHow = false }) {
                HOOKS.forEach { n -> DropdownMenuItem(text = { Text(label(n)) }, onClick = { how = n; pickHow = false }) }
            }
        }
        Box(Modifier.weight(1f)) {
            drop("Hook onto anchor", Icons.Filled.MyLocation) { pickAnchor = true }
            DropdownMenu(pickAnchor, { pickAnchor = false }) {
                val hook = { id: String? -> pickAnchor = false; vm.hookOnto(el.id, how, id); onHooked() }
                DropdownMenuItem(text = { Text("New global anchor") }, leadingIcon = { Icon(Icons.Filled.Add, null) }, onClick = { hook(null) })
                // the scene's own first; none that moves with this element: it would pull itself
                doc.anchors.filter { a -> a.elementId?.let { !doc.isInside(it, el.id) } != false }.sortedBy { it.elementId != null }.forEach { a ->
                    val on = doc.element(a.elementId)
                    DropdownMenuItem(
                        text = { Text(a.name.ifBlank { "Anchor" } + if (on == null) " (global)" else " (on ${on.name.ifBlank { on.kind.label }})") },
                        leadingIcon = { Icon(Icons.Filled.MyLocation, null, tint = Color(a.colorArgb)) }, onClick = { hook(a.id) },
                    )
                }
            }
        }
    }
}

/** The element's own anchor: where it turns and scales, and the default point of its effects. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PivotSection(el: Element, ui: EditorUi, vm: EditorViewModel, onPlace: (Placing?) -> Unit) {
    val pv = el.pivot
    CompactToggle("Own anchor (pivot)", pv.on) { v -> vm.setPivot(el.id, v, pv.x, pv.y) }
    Hint(
        if (pv.on) "Rotation and scale turn about it, and every effect whose point is \"Default\" uses it (motion and visual effects). " +
            "Moving it does not move the element. Green mark on the preview."
        else "Off: the element turns about its center and every effect uses its own default point (e.g. the bottom for wobble).",
    )
    if (!pv.on) return
    val placing = ui.placing?.kind == Placing.Kind.PIVOT && ui.placing.id == el.id
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(
            placing, { if (placing) onPlace(null) else { vm.commit(); onPlace(Placing(Placing.Kind.PIVOT, el.id, "Anchor of ${el.name.ifBlank { el.kind.label }}")) } },
            label = { Text("Place on preview", fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Filled.OpenWith, null, Modifier.size(14.dp)) },
            modifier = Modifier.height(28.dp).toggleMark(placing),
        )
        listOf("Center" to (0f to 0f), "Bottom" to (0f to 1f), "Top" to (0f to -1f), "Left" to (-1f to 0f), "Right" to (1f to 0f)).forEach { (n, p) ->
            FilterChip(false, { vm.setPivotAt(el.id, p.first, p.second) }, label = { Text(n, fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
        }
    }
    CompactSlider("Anchor X", pv.x, -0.75f..0.75f, 0f, { v -> vm.setPivot(el.id, true, v, pv.y, live = true) }, vm::commit, "%+.2f")
    CompactSlider("Anchor Y", pv.y, -0.75f..0.75f, 0f, { v -> vm.setPivot(el.id, true, pv.x, v, live = true) }, vm::commit, "%+.2f")
}

/** Image tab: name, size, opacity and what the element is made of (picture, particles, bundle). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ElementMenu(ui: EditorUi, vm: EditorViewModel, imageThumbs: Map<String, ImageBitmap>, onColor: ColorOpener, onPlace: (Placing) -> Unit, onImport: MediaImporter = {}, onTextureEditor: (String) -> Unit = {}, particles: ParticlePage = ParticlePage.GENERAL) {
    val el = ui.selected ?: return NoElement()
    val doc = ui.doc
    if (el.kind == ElementKind.PARTICLES && particles != ParticlePage.GENERAL) return ParticlesSection(el, doc, vm, imageThumbs, onColor, particles)
    if (el.kind == ElementKind.PARTICLES) ParticleHeader(el, vm)
    // (only what has a picture has something in it)
    if (el.kind.pictured || el.placeholder) Foldout("element", el.kind.label, Icons.Filled.Tune) {
        Props.transformSpecs.filter { it.key !in TRANSFORM_KEYS && it.key != "opacity" }.forEach { spec ->
            if (spec.key == "size" && !el.kind.pictured) return@forEach
            val path = Props.transform(el.id, spec.key)
            ParamControl(spec, Props.number(doc, path) ?: spec.default, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path)
        }
        if (el.kind.pictured) {
            // the picture only: children, motion and anchors stay as they are
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    el.transform.flipX, { vm.editSel { it.copy(transform = it.transform.copy(flipX = !it.transform.flipX)) } },
                    label = { Text("Flip", fontSize = 11.sp) },
                    leadingIcon = { Icon(Icons.Filled.Flip, "Flip horizontally", Modifier.size(16.dp)) },
                    modifier = Modifier.weight(1f).height(32.dp).toggleMark(el.transform.flipX),
                )
                FilterChip(
                    el.transform.flipY, { vm.editSel { it.copy(transform = it.transform.copy(flipY = !it.transform.flipY)) } },
                    label = { Text("Flip", fontSize = 11.sp) },
                    leadingIcon = { Icon(Icons.Filled.Flip, "Flip vertically", Modifier.size(16.dp).rotate(90f)) },
                    modifier = Modifier.weight(1f).height(32.dp).toggleMark(el.transform.flipY),
                )
            }
        }
        if (el.placeholder) Hint("Placeholder from a prefab: pick a picture below (or add an image in Layers).")
        if (el.kind == ElementKind.IMAGE) {
            SectionDivider()
            val imgPath = Props.image(el.id)
            val isInput = doc.globals.any { it.path == imgPath }
            val linkFrom = doc.links.lastOrNull { it.enabled && it.kind == com.subspace.stickerlab.data.LinkKind.IMAGE && it.target == imgPath }
                ?.let { doc.element(Props.elementOf(it.source)) }
            val setImage: (String) -> Unit = { n -> vm.setElementImage(el.id, n) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Picture" + if (isInput) " 📌" else "", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp).weight(1f))
                FilterChip(isInput, { vm.toggleGlobal(imgPath) }, label = { Text("Pin", fontSize = 11.sp) }, modifier = Modifier.height(28.dp).toggleMark(isInput))
            }
            PicturePicker(el.image, imageThumbs, enabled = linkFrom == null, onPick = setImage, onImport = { onImport(setImage) })
            val others = doc.elements.filter { it.isImage && it.id != el.id }
            if (others.isNotEmpty()) {
                Text("Same picture as", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(linkFrom == null, { vm.linkImage(el.id, null) }, label = { Text("Own picture", fontSize = 10.sp) }, modifier = Modifier.height(26.dp).toggleMark(linkFrom == null))
                    others.forEach { o ->
                        FilterChip(
                            linkFrom?.id == o.id, { vm.linkImage(el.id, o.id) },
                            label = { Text(o.name.ifBlank { o.kind.label }, fontSize = 10.sp, maxLines = 1) }, modifier = Modifier.height(26.dp).toggleMark(linkFrom?.id == o.id),
                        )
                    }
                }
                if (linkFrom != null) Hint("Linked: shows the picture of \"${linkFrom.name}\" and changes with it.")
            }
        }
    }
    if (el.kind == ElementKind.IMAGE) SheetSection(el, vm)
    if (el.kind == ElementKind.TEXT) {
        Foldout("text", "Text", Icons.Filled.TextFields) { TextMenu(el, doc, vm, onColor) }
    }
    if (el.kind == ElementKind.SHAPE) {
        val name = com.subspace.stickerlab.data.ShapeSpecs.SHAPES.getOrElse(Math.round(el.shapeValue("shape"))) { "" }
        Foldout("shape", "Shape: $name", Icons.Filled.Category) {
            ShapeMenu(el, doc, vm, onColor)
            ToTextureButton(el, vm) { onTextureEditor(el.id) }
        }
    }
    if (el.kind == ElementKind.TEXTURE) {
        Foldout("texture", "Texture", Icons.Filled.Brush) { TextureMenu(el, vm) { onTextureEditor(el.id) } }
    }
    if (el.kind == ElementKind.PARTICLES) {
        ParticlesSection(el, doc, vm, imageThumbs, onColor, particles)
    }
    if (el.kind == ElementKind.FX_BUNDLE) {
        SectionDivider()
        BundleSection(el, doc, vm)
    }
    if (el.kind == ElementKind.BACKGROUND) {
        Foldout("background", "Panel", Icons.Filled.Wallpaper) { BackgroundMenu(el, vm, onColor) }
    }
    if (el.kind == ElementKind.FAKE_MOTION) {
        val fk = el.fake
        fun setFake(f: (com.subspace.stickerlab.data.FakeMotionSettings) -> com.subspace.stickerlab.data.FakeMotionSettings) =
            vm.editSel(live = true) { it.copy(fake = f(it.fake)) }
        CompactSlider("Panning X", fk.panX, -3f..3f, 0f, { v -> setFake { it.copy(panX = v) } }, vm::commit, "%+.2f", propPath = com.subspace.stickerlab.data.Props.fake(el.id, "panX"))
        CompactSlider("Panning Y", fk.panY, -3f..3f, 0f, { v -> setFake { it.copy(panY = v) } }, vm::commit, "%+.2f", propPath = com.subspace.stickerlab.data.Props.fake(el.id, "panY"))
        Hint("Panning: a steady drift the content feels, in frame widths per loop (+X right, +Y down). Motion blur, trails and particles left behind stream out behind it, and floppy bones bend back as in the wind; the content stays in place.")
        Hint("Fake motion: give it a motion (Motion tab). Everything inside stays where it is, but feels that motion: Jiggle and floppy bones swing, motion blur and trails smear, particles are left behind as if it moved. The cross on the preview shows the motion felt.")
    }
    if (el.kind == ElementKind.FAKE_TIME) FakeTimeSection(el, doc, vm)
    if (el.kind == ElementKind.FORCE_FIELD) Foldout("field", "Fields", Icons.Filled.Air) { FieldElementSection(el, doc, vm) }
    if (el.kind == ElementKind.COLLIDER) Foldout("collider", "Collider", Icons.Filled.SportsBaseball) { ColliderSection(el, doc, vm) }
    if (el.kind == ElementKind.GROUP) {
        Hint("An Empty is an invisible placeholder: everything inside it moves, turns, scales and fades with it, its motion included. Shown as a cross on the preview while selected.")
    }
}

/** A Text element: its text, font, alignment, colors, outline and spacing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextMenu(el: Element, doc: AnimDoc, vm: EditorViewModel, onColor: ColorOpener) {
    val t = el.text
    fun set(live: Boolean = false, f: (com.subspace.stickerlab.data.TextSettings) -> com.subspace.stickerlab.data.TextSettings) =
        vm.editSel(live) { it.copy(text = f(it.text)) }
    val host = LocalPropHost.current
    val textPath = Props.textOf(el.id)
    var value by remember(el.id) { mutableStateOf(t.text) }
    // undo / paste / links change the text from outside: show it
    androidx.compose.runtime.LaunchedEffect(t.text) { if (value != t.text) value = t.text }
    Row(verticalAlignment = Alignment.CenterVertically) {
        val type: (String) -> Unit = { value = it; set(live = true) { s -> s.copy(text = it) } }
        OutlinedTextField(
            value, type,
            label = { Text("Text (new line = ↵)" + if (host?.input(textPath) == true) " 📌" else "") },
            modifier = Modifier.weight(1f).typeAboveKeyboard("Text of ${el.name.ifBlank { "the element" }}", value, type, singleLine = false, onDone = vm::commit),
            textStyle = MaterialTheme.typography.bodyMedium, maxLines = 6,
        )
        if (host != null) MiniButton(Icons.Filled.MoreVert, "Copy / paste / link / pin") { host.open(textPath) }
    }
    FontPicker(t) { font, file -> set { it.copy(font = font, fontFile = file) } }
    if (t.text.contains('\n')) {
        com.subspace.stickerlab.ui.common.ChoiceBar(com.subspace.stickerlab.data.TextAlign.entries.toList(), { t.align == it }, { it.label }) { a -> set { it.copy(align = a) } }
    }
    val fillPath = Props.textColor(el.id, "fill")
    val outlinePath = Props.textColor(el.id, "outline")
    ColorRow("Color", t.colorArgb, PATTERN_COLORS, onPick = { v -> set { it.copy(colorArgb = v) } }, onCustom = { onColor("Text color", fillPath, PATTERN_COLORS) }, propPath = fillPath)
    ColorRow("Outline", t.outlineArgb, PATTERN_COLORS, onPick = { v -> set { it.copy(outlineArgb = v) } }, onCustom = { onColor("Text outline", outlinePath, PATTERN_COLORS) }, propPath = outlinePath)
    Props.textSpecs.forEach { spec ->
        if (spec.key == "lines" && !t.text.contains('\n')) return@forEach
        val path = Props.textNumber(el.id, spec.key)
        ParamControl(spec, Props.number(doc, path) ?: spec.default, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path)
    }
    Hint("Size sets the long edge of the text in the frame. Effects, motion and anchors work as on an image.")
}

/** Settings of a Shape: which shape (tiles drawing each), its values and colors. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShapeMenu(el: Element, doc: AnimDoc, vm: EditorViewModel, onColor: ColorOpener) {
    val S = com.subspace.stickerlab.data.ShapeSpecs
    val kind = Math.round(el.shapeValue("shape"))
    val accent = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    var query by remember { mutableStateOf("") }
    MenuSearchField(query, { query = it }, "Search shapes", Modifier.fillMaxWidth().padding(bottom = 6.dp))
    if (S.SHAPES.none { it.contains(query.trim(), ignoreCase = true) }) Hint("Nothing found.")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        S.SHAPES.forEachIndexed { i, name ->
            if (!name.contains(query.trim(), ignoreCase = true)) return@forEachIndexed
            val path = remember(i) {
                val p = com.subspace.stickerlab.anim.ShapePictures.path(Element(id = "", name = "", kind = ElementKind.SHAPE, shape = mapOf("shape" to i.toFloat())))
                val b = android.graphics.RectF(); p.computeBounds(b, true)
                p.transform(android.graphics.Matrix().apply { setRectToRect(b, android.graphics.RectF(0f, 0f, 1f, 1f), android.graphics.Matrix.ScaleToFit.CENTER) })
                p
            }
            val sel = i == kind
            Column(
                Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                    .background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { vm.editSel { it.copy(shape = it.shape + ("shape" to i.toFloat())) } }
                    .padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                androidx.compose.foundation.Canvas(Modifier.size(30.dp)) {
                    val cp = android.graphics.Path(path).apply { transform(android.graphics.Matrix().apply { setScale(size.width, size.height) }) }.asComposePath()
                    drawPath(cp, if (sel) accent else ink)
                }
                Text(name, fontSize = 9.sp, maxLines = 1)
            }
        }
    }
    S.params.forEach { spec ->
        if (spec.visible?.invoke { k -> el.shapeValue(k) } == false) return@forEach
        val path = Props.shape(el.id, spec.key)
        ParamControl(spec, el.shapeValue(spec.key), { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path)
    }
    S.colors.forEach { cs ->
        val path = Props.shapeColor(el.id, cs.key)
        ColorRow(
            cs.label, el.shapeColor(cs.key), PATTERN_COLORS,
            onPick = { v -> vm.editSel { it.copy(shapeColors = it.shapeColors + (cs.key to v)) } },
            onCustom = { onColor("Shape ${cs.label.lowercase()}", path, PATTERN_COLORS) }, propPath = path,
        )
    }
    Hint("Size sets the long edge of the shape in the frame. Effects (gradient, glow, outline…), motion and anchors work as on an image.")
}

/** A font shown in itself (Compose font family of the typeface the renderer uses). */
private fun previewFamily(t: com.subspace.stickerlab.data.TextSettings) =
    runCatching { androidx.compose.ui.text.font.FontFamily(com.subspace.stickerlab.anim.Fonts.typeface(t)) }.getOrNull()

/**
 * The font of a text: the built-in fonts, then under "More fonts" the fonts of the device and
 * fonts imported into the app (.ttf / .otf files, kept for all projects), each shown in itself.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FontPicker(t: com.subspace.stickerlab.data.TextSettings, onPick: (com.subspace.stickerlab.data.TextFont, String) -> Unit) {
    val Fonts = com.subspace.stickerlab.anim.Fonts
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var imported by remember { mutableStateOf(Fonts.imported()) }
    var importNote by remember { mutableStateOf<String?>(null) }
    val importer = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ref = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val name = runCatching {
                    context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                }.getOrNull()
                runCatching { Fonts.import(context, uri, name) }.getOrNull()
            }
            if (ref == null) importNote = "That file is not a font this device can read (.ttf / .otf)."
            else { importNote = null; imported = Fonts.imported(); onPick(t.font, ref) }
        }
    }
    Text("Font", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        com.subspace.stickerlab.data.TextFont.entries.forEach { f ->
            val fam = remember(f) { previewFamily(com.subspace.stickerlab.data.TextSettings(font = f)) }
            FilterChip(
                t.fontFile.isEmpty() && t.font == f, { onPick(f, "") },
                label = { Text(f.label, fontSize = 12.sp, fontFamily = fam) }, modifier = Modifier.height(28.dp).toggleMark(t.fontFile.isEmpty() && t.font == f),
            )
        }
    }
    val more = t.fontFile.isNotEmpty()
    Foldout("morefonts", "More fonts" + if (more) ": ${Fonts.label(t.fontFile)}" else "", Icons.Filled.TextFields, defaultOpen = false) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            androidx.compose.material3.FilledTonalButton(onClick = { importer.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream", "*/*")) }, modifier = Modifier.height(32.dp)) {
                Text("Import font file…", fontSize = 12.sp)
            }
            if (more && t.fontFile.startsWith("app:")) {
                androidx.compose.material3.TextButton(onClick = { Fonts.delete(t.fontFile); imported = Fonts.imported(); onPick(t.font, "") }) { Text("Delete this font", fontSize = 12.sp) }
            }
        }
        importNote?.let { Hint(it) }
        Hint("Free fonts: e.g. fonts.google.com or fontsquirrel.com, download a .ttf / .otf and import it here. Imported fonts are kept for all projects.")
        var query by remember { mutableStateOf("") }
        val system = remember { Fonts.system }
        OutlinedTextField(
            query, { query = it }, label = { Text("Search fonts") }, singleLine = true, keyboardOptions = com.subspace.stickerlab.ui.common.submitOptions(search = true), keyboardActions = com.subspace.stickerlab.ui.common.submitActions(), textStyle = MaterialTheme.typography.bodySmall,
            modifier = Modifier.fillMaxWidth().typeAboveKeyboard("Search fonts", query, { query = it }, keyboardOptions = com.subspace.stickerlab.ui.common.submitOptions(search = true)),
        )
        @Composable
        fun list(title: String, refs: List<String>) {
            val shown = refs.filter { query.isBlank() || Fonts.label(it).contains(query, ignoreCase = true) }
            if (shown.isEmpty()) return
            Text(title, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                shown.take(80).forEach { ref ->
                    val fam = remember(ref) { previewFamily(com.subspace.stickerlab.data.TextSettings(fontFile = ref)) }
                    FilterChip(t.fontFile == ref, { onPick(t.font, ref) }, label = { Text(Fonts.label(ref), fontSize = 12.sp, fontFamily = fam, maxLines = 1) }, modifier = Modifier.height(28.dp).toggleMark(t.fontFile == ref))
                }
            }
            if (shown.size > 80) Hint("${shown.size - 80} more: search to find them.")
        }
        list("Imported", imported)
        list("On this device", system)
        if (imported.isEmpty() && system.isEmpty()) Hint("No extra fonts found on this device: import one.")
    }
}

/** Settings of an FX Bundle: what it reaches, and a list of what it reaches right now. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BundleSection(el: Element, doc: AnimDoc, vm: EditorViewModel) {
    val b = el.bundle
    fun set(f: (BundleSettings) -> BundleSettings) = vm.editSel { it.copy(bundle = f(it.bundle)) }
    Text("FX Bundle applies to", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
    com.subspace.stickerlab.ui.common.ChoiceBar(BundleTarget.entries.toList(), { b.target == it }, { it.label }) { t -> set { it.copy(target = t) } }
    Text("Only", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
    com.subspace.stickerlab.ui.common.ChoiceBar(BundleFilter.entries.toList(), { b.only == it }, { it.label }) { f -> set { it.copy(only = f) } }
    CompactToggle("Effects (Effects tab of this bundle)", b.effects) { v -> set { it.copy(effects = v) } }
    CompactToggle("Motion (Motion tab of this bundle)", b.motion) { v -> set { it.copy(motion = v) } }
    if (b.target == BundleTarget.CHILDREN) {
        CompactToggle("Content moves as one (off: each element on its own)", b.motionAsGroup) { v -> set { it.copy(motionAsGroup = v) } }
    }
    CompactToggle("Effects reach everything inside the target", b.deep) { v -> set { it.copy(deep = v) } }
    CompactToggle("Effects before the element's own (else after)", b.effectsFirst) { v -> set { it.copy(effectsFirst = v) } }
    val bs = Bundles(doc)
    val fx = bs.effectTargets(el).joinToString(", ") { it.name.ifBlank { it.kind.label } }
    val mo = if (b.target == BundleTarget.CHILDREN && b.motionAsGroup) "the bundle itself (its content follows)"
    else bs.motionTargets(el).joinToString(", ") { it.name.ifBlank { it.kind.label } }
    Hint("Effects → ${fx.ifBlank { "nothing" }}\nMotion → ${mo.ifBlank { "nothing" }}" + if (!el.visible) "\n(hidden: the bundle is off)" else "")
    Hint("Hide the bundle (Layers) to switch it off. Duplicate it or save it as a prefab to reuse it.")
}

private fun navLooks(vararg l: Pair<ImageVector, Long>) = l.map { (i, c) -> com.subspace.stickerlab.ui.common.NavLook(i, Color(c)) }

/** The parts of a particle system's settings, each an icon in the bar on top of the Element tab. */
enum class ParticlePage(val label: String, val icon: ImageVector, val color: Color, /** Its groups of settings, one shown at a time. */ val groups: List<String> = emptyList(), /** How they look in their bar. */ val looks: List<com.subspace.stickerlab.ui.common.NavLook> = emptyList()) {
    GENERAL("General", Icons.Filled.Tune, Color(0xFF5C7CFA)), EMISSION("Emission", Icons.Filled.Grain, Color(0xFFF57C00), listOf("Emission", "Emitter", "Direction"),
        navLooks(Icons.Filled.Grain to 0xFFF57C00, Icons.Filled.CenterFocusStrong to 0xFFD9A51E, Icons.Filled.Explore to 0xFF5C9DFF)),
    VISUAL("Visual", Icons.Filled.Palette, Color(0xFFE0407B), listOf("Shape", "Color", "Fade", "Size"),
        navLooks(Icons.Filled.Category to 0xFF9179F2, Icons.Filled.Palette to 0xFFE0407B, Icons.Filled.BlurOn to 0xFF6F9DB8, Icons.Filled.PhotoSizeSelectLarge to 0xFF43A047)),
    MOVEMENT("Movement", Icons.Filled.Air, Color(0xFF00A3B4), listOf("Distance", "Forces", "Behavior", "Spin"),
        navLooks(Icons.Filled.Straighten to 0xFF00A3B4, Icons.Filled.ArrowDownward to 0xFFF57C00, Icons.Filled.Route to 0xFFB57BEE, Icons.AutoMirrored.Filled.RotateRight to 0xFF43A047)),
    TRAIL("Trail", Icons.Filled.Timeline, Color(0xFF43A047));

    private val key = "ps/nav/" + name.lowercase()
    /** The group shown (kept like the foldouts). */
    var group: Int
        get() = com.subspace.stickerlab.ui.common.Folds.openIndex(key).coerceIn(0, (groups.size - 1).coerceAtLeast(0))
        set(i) = com.subspace.stickerlab.ui.common.Folds.setIndex(key, i)
}

/** The bar of a part's groups, under the bar of the parts: both stay while the settings scroll. */
@Composable
internal fun ParticleGroupBar(page: ParticlePage) {
    com.subspace.stickerlab.ui.common.Folds.Init()
    if (page.groups.size > 1) com.subspace.stickerlab.ui.common.SubNavbar(page.groups, page.group, Modifier.padding(bottom = 4.dp), looks = page.looks) { page.group = it }
}

/** One setting of the particles: a slider, or a choice by pictures; one that can be random has the die, or its range. */
@Composable
private fun ParticleParam(k: String, el: Element, doc: AnimDoc, vm: EditorViewModel, imageThumbs: Map<String, ImageBitmap>) {
    // (what the speed setting is goes by the mode)
    val spec = ParticleSpecs.param(k)?.let { if (k == "speed" && el.particle("flyMode") < 0.5f) it.copy(label = "Distance", track = com.subspace.stickerlab.data.TrackHint.WIDTH) else it } ?: return
    val path = Props.particle(el.id, k)
    val rz = ParticleSpecs.randomField(el, k)
    when {
        // the old "additive" switch shows as Add; picking a blend replaces it
        k == "blend" -> ParticleBlendPicker(el, doc, spec.label, path, imageThumbs) { i ->
            vm.editSel { it.copy(particles = it.particles + ("blend" to i.toFloat()) + ("additive" to if (i == 1) 1f else 0f)) }
        }
        k == "colorMode" -> ParticleColorPicker(el, doc, spec.label, path) { i -> vm.editSel { it.copy(particles = it.particles + (k to i.toFloat())) } }
        k == "trailBlend" -> TrailBlendPicker(el, doc, spec.label, path) { i -> vm.editSel { it.copy(particles = it.particles + (k to i.toFloat())) } }
        k == "trailColor" -> TrailColorPicker(el, doc, spec.label, path) { i -> vm.editSel { it.copy(particles = it.particles + (k to i.toFloat())) } }
        k == "emitter" -> EmitterPicker(el, spec.label, path) { i -> vm.editSel { withEmitter(doc, it, i) } }
        rz != null -> RandomizerControl(el, rz, vm)
        else -> Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                ParamControl(spec, el.particle(k), { v -> vm.editSel(live = true) { it.copy(particles = it.particles + (k to v)) } }, vm::commit, path)
            }
            if (k in ParticleSpecs.RANDOM_FIELDS) { Spacer(Modifier.width(4.dp)); RandomButton(false, spec.label) { vm.editSel { ParticleSpecs.setRandom(it, k, true) } } }
        }
    }
}

/**
 * The particle settings in groups: of each part ([ParticlePage]) the group picked in its bar ([ParticleGroupBar]) shows. The random values ("…Var") are randomizers now (range + distribution, [RandomizerControl]).
 */
@Composable
private fun ParticleHeader(el: Element, vm: EditorViewModel) {
    PanelTitle("Particle system", Icons.Filled.Grain, Props.particlesAll(el.id))
    // the menu new systems are added from; here it changes this one
    androidx.compose.material3.FilledTonalButton(onClick = { vm.openParticleMenuFor(el) }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.Bookmarks, null, Modifier.size(16.dp))
        Text("Browse ${com.subspace.stickerlab.data.ParticlePresets.names.size} ready-made systems…", fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
    }
    Spacer(Modifier.height(6.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParticlesSection(el: Element, doc: AnimDoc, vm: EditorViewModel, imageThumbs: Map<String, ImageBitmap>, onColor: ColorOpener, page: ParticlePage) {
    @Composable
    fun params(vararg keys: String) {
        val em = el.particle("emitter").roundToInt()
        // (each its own group, and no leaving the loop early: a setting that turned random broke the composition)
        for (k in keys) if (!((k == "emitW" || k == "emitH") && (em == 0 || em == 5 || (k == "emitH" && em == 1) || (em == ParticleSpecs.EMITTER_PICTURE && el.particle("emitOn") > 0.5f)))) androidx.compose.runtime.key(k) { ParticleParam(k, el, doc, vm, imageThumbs) }
    }
    @Composable
    fun random(key: String) = ParticleSpecs.randomizer(key)?.let { RandomizerControl(el, it, vm) }

    /** Settings that belong together, in a box with a title that folds. */
    @Composable
    fun box(key: String, title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) = Foldout("ps/f/$key", title, icon, content = content)

    /** The picked one of the part's [groups] (by their names in [ParticlePage.groups]). */
    @Composable
    fun menu(groups: Map<String, @Composable ColumnScope.() -> Unit>) {
        val shown = page.groups.getOrNull(page.group)?.let { groups[it] } ?: groups.values.first()
        com.subspace.stickerlab.ui.common.PackedColumn(Modifier.fillMaxWidth()) { shown(this) }
    }
    /** The scene's anchors to pick one from; [none] = what none of them is called. */
    @Composable
    fun anchorChips(picked: String, none: String, onPick: (String) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val cur = picked.takeIf { id -> doc.anchors.any { it.id == id } } ?: ""
        FilterChip(cur.isEmpty(), { onPick("") }, label = { Text(none, fontSize = 11.sp) }, modifier = Modifier.height(28.dp).toggleMark(cur.isEmpty()))
        doc.anchors.forEach { a ->
            FilterChip(
                cur == a.id, { onPick(a.id) },
                label = { Text(a.name.ifBlank { "Anchor" }, fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.height(28.dp).toggleMark(cur == a.id),
                leadingIcon = { Box(Modifier.size(10.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(a.colorArgb))) },
            )
        }
    }
    /** What the space [key] means; in "Anchor" space the anchor to measure from. */
    @Composable
    fun spaceInfo(key: String, what: String) {
        when (el.particle(key).roundToInt()) {
            ParticleSpecs.SPACE_GLOBAL -> Hint("Global: $what is measured on the frame (90° = down), however the system turns.")
            ParticleSpecs.SPACE_ANCHOR -> {
                Hint("Anchor: $what is measured from the anchor: 90° = toward it, -90° = away from it.")
                anchorChips(el.particleAnchor, "Emitter center") { a -> vm.editSel { it.copy(particleAnchor = a) } }
                if (doc.anchors.isEmpty()) Hint("No anchors yet: add one (Library › Anchors) to point at a place of the scene; until then the emitter's center counts.")
            }
            ParticleSpecs.SPACE_SKIN -> Hint("Skin: $what is measured from the outer side of the emitter where each one is born: -90° = straight off it, 90° = into it, 0° = along it.")
            else -> Hint("Local: $what turns with the system.")
        }
    }
    val colorMode = el.particle("colorMode").roundToInt()
    when (page) {
    ParticlePage.EMISSION -> menu(
        mapOf(
            "Emission" to {
                box("amount", "Amount", Icons.Filled.Grain) { params("count") }
                box("loop", "Loop", Icons.Filled.Loop) { params("cycles", "seed") }
            },
            "Emitter" to { box("emitter", "Where they are born", Icons.Filled.CropFree) {
                params("emitter")
                ShapeEmitterSettings(el, doc, vm, imageThumbs) { keys -> params(*keys.toTypedArray()) }
                params("emitW", "emitH")
                val em = el.particle("emitter").roundToInt()
                if (em in 1..4 || em == ParticleSpecs.EMITTER_SHAPE || em == ParticleSpecs.EMITTER_PICTURE && el.particle("emitOn") < 0.5f) Hint("On the preview: drag the handles to make it larger or smaller (while paused).")
            } },
            "Direction" to {
                box("direction", "Direction and spread", Icons.Filled.Explore) {
                    DirectionDials(el, vm)
                    params("dirSpace"); spaceInfo("dirSpace", "Direction")
                    if (el.particle("dirSpace").roundToInt() < ParticleSpecs.SPACE_ANCHOR) Hint("On the preview: the arrow sets the direction and how far they fly, the two dots the spread (while paused).")
                }
            },
        ),
    )
    ParticlePage.MOVEMENT -> menu(
        mapOf(
            "Distance" to {
                val bySpeed = el.particle("flyMode") > 0.5f
                box("speed", if (bySpeed) "Speed and lifetime" else "Distance", if (bySpeed) Icons.Filled.Speed else Icons.Filled.Straighten) {
                    com.subspace.stickerlab.ui.common.SegmentedBar(listOf("Distance", "Speed + lifetime"), if (bySpeed) 1 else 0) { i ->
                        if (i != (if (bySpeed) 1 else 0)) vm.editSel { ParticleSpecs.flyBy(it, i) }
                    }
                    params("speed")
                    // (by distance they live the whole cycle; a shorter life they already have can still be changed)
                    if (bySpeed || el.particle("life") < 0.999f || ParticleSpecs.randomField(el, "life") != null) params("life")
                    params("drag")
                    ParticleSpecs.randomizer("distR")?.let { rz ->
                        RandomizerControl(el, if (bySpeed) rz else ParticleSpecs.Randomizer(rz.key, "Distance (× distance)", rz.min, rz.max, rz.lo, rz.hi, rz.format, rz.legacy), vm)
                    }
                    Hint(if (bySpeed) "Speed 1 = one frame's width in a loop: the longer they live, the farther they get; drag takes from it." else "How far they get in their life, whatever drag and repeats are.")
                }
            },
            "Forces" to {
                box("gravity", "Gravity", Icons.Filled.Download) {
                    params("gravity")
                    Row(verticalAlignment = Alignment.CenterVertically) { ParticleAngle(el, "gravityDir", vm, Modifier.weight(1f)); Spacer(Modifier.weight(1f)) }
                    if (ParticleSpecs.randomField(el, "gravityDir") != null) DistributionCurve(el, "gravityDir", vm)
                    params("gravitySpace"); spaceInfo("gravitySpace", "Gravity direction")
                }
                box("noise", "Noise", Icons.Filled.Waves) {
                    params("noise", "noiseFreq")
                    val shown = vm.appPrefs.settings.collectAsState().value.noiseOverlay
                    CompactToggle("Show on the preview", shown, Icons.Filled.Visibility) { on -> vm.appPrefs.update { it.copy(noiseOverlay = on) } }
                    if (shown) Hint(
                        if (el.particle("noise") == 0f && ParticleSpecs.randomField(el, "noise") == null) "The noise is at 0: nothing to show yet."
                        else "White, dashed: the way particles fly without the noise. Purple: with it. The line between the dots: how far it pushes them off right now.",
                    )
                }
                box("fields", "Force fields", Icons.Filled.Air) { SceneFieldList(el, doc, vm) { params("fieldPull") }; OwnFields(el, vm) }
            },
            "Behavior" to {
                box("behind", "What the particles move with", Icons.Filled.OpenWith) {
                    params("leaveBehind")
                    when (el.particle("leaveBehind").roundToInt()) {
                        ParticleSpecs.SPACE_GLOBAL -> Hint("Global: once born they stay in the scene, a trail where the system moves.")
                        ParticleSpecs.SPACE_ANCHOR -> {
                            Hint("Anchor: born where the system is, then they move, turn and grow with this anchor.")
                            anchorChips(el.particleSpaceAnchor, "None") { a -> vm.editSel { it.copy(particleSpaceAnchor = a) } }
                            if (doc.anchors.isEmpty()) Hint("No anchors yet: add one to the element they should go with (Library › Anchors); until then they stay in the scene.")
                        }
                        else -> Hint("Local: they move and turn with the system.")
                    }
                }
                box("along", "Along the motion", Icons.Filled.Air) { params("alignToMotion", "stretch") }
            },
            "Spin" to {
                box("spin", "Spin", Icons.Filled.Cached) { params("spin", "spinDrag"); random("spinR") }
                box("angle", "Angle at birth", Icons.Filled.Explore) { random("angleR") }
            },
        ),
    )
    ParticlePage.VISUAL -> menu(
        mapOf(
            "Shape" to {
            // the shape is picked in the browser only (no list of buttons here)
            val anim = el.particle("anim").roundToInt()
            ParticleShapeList(el, doc, vm, imageThumbs, onColor)
            if (anim > 0 || el.particleLayers.any { it.anim > 0 }) {
                val sm = ParticleSpecs.param("sheetMode")!!
                ParamControl(sm, el.particle("sheetMode"), { v -> vm.editSel { it.copy(particles = it.particles + ("sheetMode" to v)) } }, {}, Props.particle(el.id, "sheetMode"))
            }
            if (anim == 0 && el.particle("shape").roundToInt() == ParticleSpecs.SHAPE_IMAGE) {
                val images = doc.elements.filter { it.kind == ElementKind.IMAGE }
                if (images.isEmpty()) Hint("Add an image to the scene to use it as the particle.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    images.forEach { s ->
                        val sel = el.particleSprite == s.id
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(56.dp).clickable { vm.editSel { it.copy(particleSprite = s.id) } }) {
                            val img = imageThumbs[s.image]
                            Box(
                                Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                                    .border(if (sel) 2.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else Color.Gray, RoundedCornerShape(8.dp)),
                            ) { if (img != null) Image(img, s.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                            Text(s.name, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                doc.element(el.particleSprite)?.takeIf { it.sheet.active }?.let { spr ->
                    val sm = ParticleSpecs.param("sheetMode")!!
                    ParamControl(sm, el.particle("sheetMode"), { v -> vm.editSel { it.copy(particles = it.particles + ("sheetMode" to v)) } }, {}, Props.particle(el.id, "sheetMode"))
                    Hint("\"${spr.name}\" is a spritesheet (${spr.sheet.count} frames): each particle shows one frame, picked as set here.")
                }
                Hint("Hide the image itself (eye in Layers) if only the particles should show it.")
            }
            },
            "Color" to {
                box("colors", "Color", Icons.Filled.Palette) {
                    params("colorMode")
                    if (colorMode == ParticleSpecs.COLOR_GRADIENT_LIFE || colorMode == ParticleSpecs.COLOR_GRADIENT_RANDOM) ParticleGradientPicker(doc, vm, onColor, el.particleGradient) { id, new -> vm.setParticleGradient(el.id, id, new) }
                    ParticleSpecs.colors.forEach { cs ->
                        val path = Props.particleColor(el.id, cs.key)
                        com.subspace.stickerlab.ui.common.HueRow(
                            cs.label, el.particleColor(cs.key), { v -> vm.editSel(live = true) { it.copy(particleColors = it.particleColors + (cs.key to v)) } }, vm::commit,
                            onCustom = { onColor(cs.label, path, PATTERN_COLORS) }, propPath = path,
                        )
                    }
                }
                box("colorR", "Random color", Icons.Filled.Casino) {
                    if (colorMode == 2 || colorMode == ParticleSpecs.COLOR_GRADIENT_RANDOM) random("mixR")
                    random("hueR")
                }
                box("blend", "Blending of the particles", Icons.Filled.Layers) { params("blend", "softness") }
                box("systemBlend", "Blending of the system: ${el.blend.label}", Icons.Filled.Layers) {
                    BlendTiles(el.blend) { b -> vm.editSel { it.copy(blend = b) } }
                }
            },
            "Fade" to {
                box("opacity", "Opacity", Icons.Filled.Opacity) { params("opacity") }
                box("fade", "Fade in and out", Icons.Filled.Gradient) { params("fadeIn", "fadeOut", "falloff") }
            },
            "Size" to {
                box("size", "Size", Icons.Filled.PhotoSizeSelectLarge) { params("size"); random("sizeR") }
                box("sizeLife", "Over its life", Icons.Filled.Timeline) { params("sizeStart", "sizeEnd") }
            },
        ),
    )
    ParticlePage.TRAIL -> menu(
        mapOf(
            "Trail" to {
                params("trail")
                if (el.particle("trail") > 0.5f) {
                    box("trailTex", "Texture", Icons.Filled.Texture) {
                        androidx.compose.material3.FilledTonalButton(onClick = { vm.openShapeMenu(1) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Texture: ${com.subspace.stickerlab.anim.TrailTextures.names.getOrElse(el.particle("trailTex").roundToInt()) { "?" }} — browse ${com.subspace.stickerlab.anim.TrailTextures.names.size} textures…", fontSize = 12.sp, maxLines = 1)
                        }
                    }
                    box("trailColor", "Color and blending", Icons.Filled.Palette) {
                        params("trailColor")
                        val mode = el.particle("trailColor").roundToInt()
                        if (mode == 5 || mode == 7) ParticleGradientPicker(doc, vm, onColor, el.trailGradient) { id, new -> vm.setTrailGradient(el.id, id, new) }
                        // (a gradient picked: its stops are all there is)
                        val own = when (mode) {
                            3 -> 1
                            4, 6, 8 -> 2
                            5, 7 -> if (doc.variables.any { it.id == el.trailGradient }) 0 else 2
                            else -> 0
                        }
                        ParticleSpecs.trailColors.take(own).forEach { cs ->
                            val path = Props.particleColor(el.id, cs.key)
                            com.subspace.stickerlab.ui.common.HueRow(
                                cs.label, el.particleColor(cs.key), { v -> vm.editSel(live = true) { it.copy(particleColors = it.particleColors + (cs.key to v)) } }, vm::commit,
                                onCustom = { onColor(cs.label, path, PATTERN_COLORS) }, propPath = path,
                            )
                        }
                        params("trailBlend", "trailOpacity", "trailFade")
                    }
                    box("trailShape", "Length and width", Icons.Filled.Timeline) { params("trailLen", "trailWidth", "trailTaper", "trailSteps") }
                    Hint("A ribbon behind every particle, following where it has been over the last part of the loop. It is drawn under the particles.")
                } else Hint("Switch the trail on to give every particle a ribbon behind it.")
            },
        ),
    )
    ParticlePage.GENERAL -> {
        box("frame", "Frame", Icons.Filled.CropFree) { params("clipToFrame") }
        Hint(
            "Loops exactly: every particle is born once per cycle at its own phase, and a system runs a whole number of " +
                "cycles (Repeats) per loop; random values only change with the cycle, so the last frame meets the first. " +
                "Effects of a particle system work on the whole frame (Global), relative to the system, or on every particle (Effects tab).",
        )
    }
    }
}

/** The gradient of a particle system's gradient color modes: a Gradient variable (Inputs tab), edited here too. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParticleGradientPicker(doc: AnimDoc, vm: EditorViewModel, onColor: ColorOpener, picked: String, onPick: (id: String?, create: Boolean) -> Unit) {
    val vars = doc.variables.filter { it.type == com.subspace.stickerlab.data.VarType.GRADIENT }
    val cur = vars.firstOrNull { it.id == picked }
    Text("Gradient (global)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        vars.forEach { v ->
            FilterChip(
                cur?.id == v.id, { onPick(v.id, false) },
                label = { Text("🌐 " + v.name, fontSize = 11.sp) }, modifier = Modifier.height(28.dp).toggleMark(cur?.id == v.id),
                leadingIcon = { GradientSwatch(v.gradient, Modifier.size(width = 18.dp, height = 10.dp)) },
            )
        }
        FilterChip(false, { onPick(null, true) }, label = { Text("+ New gradient", fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
    }
    if (cur == null) Hint("Pick or make a Gradient global; until then color 1 → 2 is used.")
    else GradientStopsEditor(
        cur.id, cur.gradient,
        { st, live -> vm.updateVariable(cur.id, live) { it.copy(stops = com.subspace.stickerlab.data.GlobalVariable.stopsOf(st)) } }, vm::commit,
        colorPath = { i -> Props.varStopColor(cur.id, i) }, title = { i -> "${cur.name}: stop ${i + 1}" }, onColor = onColor,
    )
}

// ---- Background -----------------------------------------------------------------------------

/**
 * Element tab: a Background. Its look is its Background effect (Effects tab), changed from
 * Effects › + › Backgrounds; an old document's own pattern was turned into one.
 */
@Composable
fun BackgroundMenu(el: Element, vm: EditorViewModel, onColor: ColorOpener) {
    val bg = el.mods.firstOrNull { it.type == com.subspace.stickerlab.data.EffectType.BACKGROUND }
    Text(
        if (bg != null) "Look: ${bg.title}" else if (el.mods.isEmpty()) "Empty: add its look in Effects › + › Backgrounds" else "No Background effect",
        fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 4.dp, top = 2.dp),
    )
    Hint(
        "Fills the whole frame where it sits in Layers (new ones go to the bottom), so the GIF is no longer transparent. " +
            "Its look is its Background effect: tune colors, speed and size in the Effects tab, or pick another in " +
            "Effects › + › Backgrounds (added on top of the stack; remove the old one if you want to swap). Other effects work on it like on any element; " +
            "ready-made ones are in Prefabs › Backgrounds.",
    )
}

// ---- Output ---------------------------------------------------------------------------------

/** The frame rate's timeline: unlocked in frames a second, else in the steps of a GIF's delay. */
private val FREE_FPS_TRACK = com.subspace.stickerlab.ui.common.timelineTrack(OutputSettings.MIN_FREE_FPS.toFloat()..OutputSettings.MAX_FREE_FPS.toFloat())
private val DELAY_TRACK = com.subspace.stickerlab.ui.common.timelineTrack(0f..(OutputSettings.MAX_DELAY_CS - OutputSettings.MIN_DELAY_CS).toFloat())

@Composable
fun OutputMenu(doc: AnimDoc, vm: EditorViewModel, onMatte: () -> Unit, onMakeDefault: () -> Unit, onDuplicate: () -> Unit = {}) {
    val o = doc.output
    val set: (OutputSettings.() -> OutputSettings) -> Unit = { f -> vm.update { it.copy(output = it.output.f()) } }
    val commit = vm::commit
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${o.size} × ${o.size} px export · ${doc.editorSize}px editor · ${framesText(o)} frames · %.2f s · %.1f fps".format(o.seconds, o.fps),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        com.subspace.stickerlab.ui.common.InfoButton("Timing: tap a value's name to lock it, up to two of them. A locked one stays when you change another; the one that is not locked follows. With both others free, both change by the same share.")
    }
    Foldout("out/size", "Resolution", Icons.Filled.AspectRatio) {
    val exportSizeIdx = OUTPUT_SIZES.indexOf(o.size).takeIf { it >= 0 } ?: OUTPUT_SIZES.indexOf(512)
    CompactSlider(
        "Export resolution", exportSizeIdx.toFloat(), 0f..(OUTPUT_SIZES.size - 1f), OUTPUT_SIZES.indexOf(DEF_OUTPUT.size).toFloat(),
        { v -> set { copy(size = OUTPUT_SIZES[v.roundToInt()]) } }, commit,
        icon = Icons.Filled.AspectRatio, track = Tracks.Width,
        valueText = { v -> "${OUTPUT_SIZES[v.roundToInt().coerceIn(0, OUTPUT_SIZES.lastIndex)]}" }, whole = true,
    )
    val editorSizeIdx = EDITOR_SIZES.indexOf(doc.editorSize).takeIf { it >= 0 } ?: EDITOR_SIZES.indexOf(400)
    CompactSlider(
        "Editor", editorSizeIdx.toFloat(), 0f..(EDITOR_SIZES.size - 1f), EDITOR_SIZES.indexOf(400).toFloat(),
        { v -> vm.update { it.copy(editorSize = EDITOR_SIZES[v.roundToInt().coerceIn(0, EDITOR_SIZES.lastIndex)]) } }, commit,
        icon = Icons.Filled.AspectRatio, track = Tracks.Width,
        valueText = { v -> "${EDITOR_SIZES[v.roundToInt().coerceIn(0, EDITOR_SIZES.lastIndex)]}" }, whole = true,
    )
    }
    Foldout("out/timing", "Timing", Icons.Filled.Timer) {
    // tap a label to lock that value: it stays when another one is changed. What the drag does counts from where it began (or many
    // small steps would each be rounded)
    val from = remember { arrayOfNulls<OutputSettings>(1) }
    val time: (OutputSettings.() -> OutputSettings) -> Unit = { f ->
        vm.update { d -> val o0 = from[0] ?: d.output.unfitted().also { from[0] = it }; d.copy(output = d.output.unfitted().timedAs(o0).f()) }
    }
    val timed = { from[0] = null; commit() }
    val frameRange = OutputSettings.MIN_FRAMES.toFloat()..o.maxFrames.toFloat()
    val frameTrack = remember(frameRange) { com.subspace.stickerlab.ui.common.timelineTrack(frameRange) }
    val mark: (TimingLock) -> Unit = { l -> vm.edit { it.copy(output = it.output.toggled(l)) } }
    CompactSlider(
        "Frames", o.ownFrames.toFloat(), frameRange, DEF_OUTPUT.frames.toFloat(),
        { v -> time { withFrames(v.roundToInt()) } }, timed,
        // (what the fit adds shows in brackets)
        valueText = { v -> v.roundToInt().let { n -> if (n == o.ownFrames) framesText(o) else "$n" } }, icon = Icons.Filled.Layers, track = frameTrack,
        marked = TimingLock.FRAMES in o.held, enabled = !o.follows(TimingLock.FRAMES), onMark = { mark(TimingLock.FRAMES) }, whole = true,
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            if (o.fpsUnlocked) {
                // unlocked: whole frames per second up to 60
                CompactSlider(
                    "Frame rate", o.freeFps.toFloat(), OutputSettings.MIN_FREE_FPS.toFloat()..OutputSettings.MAX_FREE_FPS.toFloat(),
                    60f,
                    { v -> time { withFps(v.roundToInt()) } }, timed,
                    icon = Icons.Filled.ShutterSpeed, track = FREE_FPS_TRACK,
                    valueText = { v -> "%d fps".format(v.roundToInt()) },
                    marked = TimingLock.RATE in o.held, enabled = !o.follows(TimingLock.RATE), onMark = { mark(TimingLock.RATE) }, whole = true,
                )
            } else {
                // faster (shorter delay) to the right: the slider runs over the delays, longest first
                fun delayAt(v: Float) = OutputSettings.MAX_DELAY_CS - v.roundToInt()
                CompactSlider(
                    "Frame rate", (OutputSettings.MAX_DELAY_CS - o.delayCs).toFloat(), 0f..(OutputSettings.MAX_DELAY_CS - OutputSettings.MIN_DELAY_CS).toFloat(),
                    (OutputSettings.MAX_DELAY_CS - DEF_OUTPUT.delayCs).toFloat(),
                    { v -> time { withDelay(delayAt(v)) } }, timed,
                    icon = Icons.Filled.ShutterSpeed, track = DELAY_TRACK,
                    valueText = { v -> fpsText(delayAt(v).coerceIn(OutputSettings.MIN_DELAY_CS, OutputSettings.MAX_DELAY_CS)) },
                    marked = TimingLock.RATE in o.held, enabled = !o.follows(TimingLock.RATE), onMark = { mark(TimingLock.RATE) },
                )
            }
        }
        // unlock past GIF's 50 fps and 128 frames (WebP and video only)
        Box(
            Modifier.size(32.dp).clickable { vm.edit { it.copy(output = it.output.withUnlocked(!it.output.fpsUnlocked)) } },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (o.fpsUnlocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                if (o.fpsUnlocked) "Back to GIF frame rates" else "Unlock up to 120 fps and 1200 frames",
                Modifier.size(18.dp),
                tint = if (o.fpsUnlocked) PreviewOrange else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (o.fpsUnlocked) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
            Icon(Icons.Filled.Warning, null, Modifier.size(14.dp), tint = PreviewOrange)
            Text(
                "Only WebP and video export support more than 50 fps. GIF uses %s, the nearest it can do. More than 128 frames make large, slow exports.".format(fpsText(o.delayCs)),
                fontSize = 11.sp, lineHeight = 14.sp, color = PreviewOrange, modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
    CompactToggle("The frame count goes to the nearest one that gives every picture of a spritesheet the same time. Your own count and the length stay", o.fitSheets, title = "Fit frames to spritesheets") { v ->
        vm.edit { it.copy(output = it.output.copy(fitSheets = v)) }
    }
    CompactSlider(
        "Frames in steps of", o.frameStep.toFloat(), 1f..24f, 1f, { v -> set { copy(frameStep = v.roundToInt().coerceAtLeast(1)) } }, commit,
        icon = Icons.Filled.Layers, valueText = { v -> if (v.roundToInt() <= 1) "any" else "%d".format(v.roundToInt()) }, whole = true,
    )
    // in 0.05 s steps
    val lengthShown = o.targetCs / 100f
    val maxLength = if (o.fpsUnlocked) MAX_FREE_LENGTH_S else MAX_LENGTH_S
    CompactSlider(
        "Length", lengthShown.coerceIn(MIN_LENGTH_S, maxLength), MIN_LENGTH_S..maxLength, DEF_OUTPUT.seconds,
        { v -> time { withLength((v * 20f).roundToInt() * 5) } }, timed,
        icon = Icons.Filled.Timer, track = LabTracks.Speed, kind = com.subspace.stickerlab.ui.common.SliderKind.TIME,
        valueText = { v -> "%.2f s".format(v) },
        marked = TimingLock.LENGTH in o.held, enabled = !o.follows(TimingLock.LENGTH), onMark = { mark(TimingLock.LENGTH) },
    )
    TimingLock.entries.firstOrNull(o::follows)?.let { l ->
        fun name(t: TimingLock) = when (t) { TimingLock.FRAMES -> "Frames"; TimingLock.RATE -> "Frame rate"; TimingLock.LENGTH -> "Length" }
        Hint(name(l) + (if (l == TimingLock.FRAMES) " follow" else " follows") + " from the two locked ones. Tap the name of one to unlock it.")
    }
    if (o.actualCs != o.targetCs) {
        val rate = if (o.fpsUnlocked) "%d fps".format(o.freeFps) else fpsText(o.delayCs)
        val why = if (o.fpsUnlocked) "whole frames per second" else "GIF timing is in 1/100 s"
        Hint("Length set to %.2f s: %.2f s with %d frames at %s (%s).".format(o.targetCs / 100f, o.seconds, o.frames, rate, why))
    }
    }
    Foldout("out/background", "Background", Icons.Filled.Wallpaper) {
    CompactToggle("Transparent background", o.transparent) { v -> vm.edit { it.copy(output = it.output.copy(transparent = v)) } }
    ColorRow(
        if (o.transparent) "Edge color (chat background)" else "Background color", o.matteArgb, MATTE_COLORS,
        onPick = { v -> vm.edit { it.copy(output = it.output.copy(matteArgb = v)) } },
        onCustom = onMatte,
    )
    if (o.transparent) GifSoftSettings(o, { v -> vm.edit { it.copy(output = v) } }, { v -> set { v } }, commit)
    }
    Foldout("out/clip", "Alpha clip", Icons.Filled.ContentCut) {
    // per format: semi-transparent pixels cut to fully on / off at "Cut at"
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        // (a GIF with soft transparency has the dots in place of the clip)
        if (!o.gifSoft) Box(Modifier.weight(1f)) { CompactToggle("GIF", o.clipGif) { v -> vm.edit { it.copy(output = it.output.copy(clipGif = v)) } } }
        Box(Modifier.weight(1f)) { CompactToggle("WebP", o.clipWebp) { v -> vm.edit { it.copy(output = it.output.copy(clipWebp = v)) } } }
        Box(Modifier.weight(1f)) { CompactToggle("PNG frame", o.clipPng) { v -> vm.edit { it.copy(output = it.output.copy(clipPng = v)) } } }
    }
    if ((o.clipGif && !o.gifSoft) || o.clipWebp || o.clipPng) {
        CompactSlider(
            "Cut at", o.clipAt, 0.02f..1f, DEF_OUTPUT.clipAt, { v -> set { copy(clipAt = v) } }, commit,
            icon = Icons.Filled.ContentCut, track = Tracks.Overlay, valueText = { v -> "%.0f%% alpha".format(v * 100) },
        )
        CompactSlider(
            "Hardness", o.clipHardness, 0f..1f, DEF_OUTPUT.clipHardness, { v -> set { copy(clipHardness = v) } }, commit,
            valueText = { v -> if (v >= 0.995f) "hard" else "%.0f%%".format(v * 100) },
        )
    }
    if (!o.transparent) Hint("Alpha clip works on transparent exports only (Background › Transparent background).")
    else Hint(
        "Pixels less opaque than Cut at become fully transparent, the others fully opaque (Hardness lower = a soft edge). " +
            "Video has no transparency. GIF without it cuts at 50 %.",
    )
    }
    Foldout("out/colors", "Colors & file size", Icons.Filled.Palette) {
    CompactSlider("Colors", o.colors.toFloat(), 16f..256f, DEF_OUTPUT.colors.toFloat(), { v -> set { copy(colors = v.roundToInt()) } }, commit, "%.0f", icon = Icons.Filled.Palette, track = Tracks.Levels)
    CompactToggle("Dither (smoother gradients, larger file)", o.dither) { v -> vm.edit { it.copy(output = it.output.copy(dither = v)) } }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)) {
        FilledTonalButton(onClick = onDuplicate, modifier = Modifier.height(34.dp)) {
            Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save as duplicate", fontSize = 12.sp)
        }
        FilledTonalButton(onClick = onMakeDefault, modifier = Modifier.height(34.dp)) {
            Icon(Icons.Filled.SettingsBackupRestore, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Use for new projects", fontSize = 12.sp)
        }
    }
    Hint(
        "GIF transparency is on / off per pixel: soft edges are blended with the edge color (or dotted, with Soft transparency). Pick the " +
            "background the GIF will be seen on (white or dark chat) for clean edges. Fewer colors and frames = smaller file.",
    )
}

/**
 * A Fake time container's clock: the time curve its content (or, Whole scene, every element and the
 * camera) is drawn at, how often per loop it runs, and the keys on it.
 */
@Composable
private fun FakeTimeSection(el: Element, doc: AnimDoc, vm: EditorViewModel) {
    val ft = el.fakeTime
    fun set(live: Boolean = false, f: (com.subspace.stickerlab.data.FakeTimeSettings) -> com.subspace.stickerlab.data.FakeTimeSettings) =
        vm.editSel(live = live) { it.copy(fakeTime = f(it.fakeTime)) }
    Foldout("faketime", "Fake time", Icons.Filled.HourglassEmpty) {
        CompactToggle(
            "Turns the time of every element and the camera, not only what is inside it", ft.global, title = "Whole scene (global time)",
        ) { v -> set { it.copy(global = v) } }
        CompactSlider("Runs per loop", ft.repeats.toFloat(), 1f..8f, 1f, { v -> set(live = true) { it.copy(repeats = Math.round(v)) } }, vm::commit, "%.0f×", whole = true)
        val index by vm.index.collectAsState()
        val t = index / doc.output.frames.coerceAtLeast(1).toFloat()
        CurveEditor(
            ft.curve.copy(perCycle = true), ft.repeats.coerceAtLeast(1), t,
            onChange = { c, live -> set(live) { it.copy(curve = c.copy(perCycle = true)) } },
            onApplyAll = null,
            onCopy = { vm.copyCurve(el, "time") },
            onPaste = vm.copiedCurve()?.let { { vm.pasteCurve(el.id, "time") } },
            keys = doc.markers, keyTime = { k -> (k * ft.repeats.coerceAtLeast(1)).let { it - kotlin.math.floor(it) } },
            onAddMarker = { vm.addMarker() }, onMarker = { id, on -> vm.updateMarker(id) { it.copy(on = on) } },
        )
        Hint(
            "Time → right, the time its content is drawn at ↑. The ends stay put, so the loop stays seamless: steeper = faster, " +
                "flat = frozen, falling = backwards. " + if (ft.global) "Whole scene: every element and the camera run on this clock." else "Drag elements into it (Layers) to put them on this clock.",
        )
    }
}
