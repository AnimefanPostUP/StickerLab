package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Animation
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
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.ShutterSpeed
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
import com.subspace.stickerlab.data.BackdropSettings
import com.subspace.stickerlab.data.BundleFilter
import com.subspace.stickerlab.data.BundleSettings
import com.subspace.stickerlab.data.BundleTarget
import com.subspace.stickerlab.data.Bundles
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.GIF_DELAYS
import com.subspace.stickerlab.data.KeySettings
import com.subspace.stickerlab.data.ModSpace
import com.subspace.stickerlab.data.MotionSpec
import com.subspace.stickerlab.data.MotionSpecs
import com.subspace.stickerlab.data.OUTPUT_SIZES
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.Pattern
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
private val DEF_BACKDROP = BackdropSettings()
private val DEF_OUTPUT = OutputSettings()

val KEY_COLORS = listOf(Color.White, Color.Black, Color(0xFF00FF00), Color(0xFF0000FF))
val PATTERN_COLORS = listOf(Color(0xFFFFD43B), Color(0xFFFF4D8D), Color(0xFF4DABF7), Color(0xFF51CF66), Color.White, Color.Black)
val TINT_COLORS = listOf(Color(0xFFFF2D55), Color(0xFFFFD43B), Color(0xFF4DABF7), Color(0xFF51CF66), Color(0xFFBE4BDB))
val MATTE_COLORS = listOf(Color.White, Color.Black, Color(0xFFE6DDD4), Color(0xFF0B141A))

/** Opens the color picker for the color at a property path. */
typealias ColorOpener = (title: String, path: String, swatches: List<Color>) -> Unit

/** Z offset from the parent: − / + step over 0 (negative = behind the parent, positive = in front). */
@Composable
private fun ZOffsetRow(z: Int, parentName: String, onChange: (Int) -> Unit) {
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

private fun motionIcon(name: String): ImageVector = when (name) {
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
    else -> Icons.Filled.Animation
}

private fun fxGet(fx: Fx, which: String) = when (which) { "amount" -> fx.amount; "speed" -> fx.speed.toFloat(); else -> fx.extra }
private fun fxSet(fx: Fx, which: String, v: Float) = when (which) {
    "amount" -> fx.copy(amount = v); "speed" -> fx.copy(speed = v.roundToInt()); else -> fx.copy(extra = v)
}

// ---- Motion ---------------------------------------------------------------------------------

/**
 * Motion of the selected element. Every effect: the main slider (tap its name: on / off), and
 * while on its other sliders, its anchor (pivot) and a popup to copy / paste / link it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MotionPanel(ui: EditorUi, vm: EditorViewModel, onPlace: (Placing) -> Unit, onTiming: (String) -> Unit = {}) {
    val el = ui.selected ?: return NoElement()
    if (el.kind == ElementKind.FOLDER) { Hint("Folders don't move. Drag the elements into an Empty (Layers) to animate them together."); return }
    if (el.kind == ElementKind.FX_BUNDLE) Hint("This motion is added to what the bundle reaches (see Sticker tab).")
    val m = el.motion
    val doc = ui.doc
    CategoryHeader("Motion", Icons.Filled.Animation, m.on) { on -> vm.editSel { it.copy(motion = it.motion.copy(on = on)) } }
    PanelTitle("${el.name.ifBlank { el.kind.label }}: all motion", motionIcon(""), Props.motionAll(el.id))
    if (el.kind == ElementKind.PARTICLES) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 4.dp)) {
            listOf(ModSpace.SYSTEM to "Moves the whole system", ModSpace.PER_PARTICLE to "Every particle (own coordinates)").forEach { (sp, label) ->
                FilterChip(
                    selected = (el.motionSpace == ModSpace.PER_PARTICLE) == (sp == ModSpace.PER_PARTICLE),
                    onClick = { vm.editSel { it.copy(motionSpace = sp) } },
                    label = { Text(label, fontSize = 11.sp) }, modifier = Modifier.height(28.dp),
                )
            }
        }
    }
    if (el.kind != ElementKind.FX_BUNDLE) MotionTargetSection(el, doc, vm)
    when (MotionCategories(m)) {
        MotionCategory.PATH -> { LinearPathSection(el, vm, ui.placing, onTiming); return }
        MotionCategory.RECORDED -> { RecordedSection(el, vm, ui.placing, onTiming); return }
        MotionCategory.STANDARD -> {}
    }
    MotionSpecs.all.forEach { spec -> FxBlock(spec, el, doc, vm, onPlace, onTiming) }
    Hint(
        "Tap a name to switch that motion on / off; effects combine. Every motion repeats a whole number " +
            "of times per loop, so the GIF loops seamlessly. Negative = other direction. Each motion turns about " +
            "its anchor: the default point, a named anchor (Anchors tab) or an own point tapped on the preview.",
    )
}

@Composable
private fun FxBlock(spec: MotionSpec, el: Element, doc: AnimDoc, vm: EditorViewModel, onPlace: (Placing) -> Unit, onTiming: (String) -> Unit) {
    val fx = el.motion.fx(spec.name)
    val set: (Fx, Boolean) -> Unit = { f, live -> vm.editSel(live) { it.copy(motion = it.motion.withFx(spec.name, f)) } }
    val main = spec.main
    CompactSlider(
        spec.label, fxGet(fx, main.key), main.min..main.max, main.default,
        { v -> set(fxSet(fx.copy(on = true), main.key, v), true) }, vm::commit, main.format ?: "%.2f",
        icon = motionIcon(spec.name), track = trackOf(main.track), enabled = fx.on,
        onToggle = { on -> set(fx.copy(on = on), false) },
        propPath = Props.motion(el.id, spec.name, main.key),
    )
    if (fx.on) {
        Column(Modifier.padding(start = 14.dp)) {
            spec.subs.forEach { p ->
                CompactSlider(
                    p.label, fxGet(fx, p.key), p.min..p.max, p.default,
                    { v -> set(fxSet(fx, p.key, v), true) }, vm::commit, p.format ?: "%.2f",
                    icon = if (p.key == "speed") Icons.Filled.Speed else null, track = trackOf(p.track),
                    propPath = Props.motion(el.id, spec.name, p.key),
                )
            }
            TimingRow(fx.timing) { onTiming(spec.name) }
            val anchorPath = Props.motionAnchor(el.id, spec.name)
            val host = LocalPropHost.current
            AnchorRow(
                "Pivot", fx.anchor, if (el.pivot.on) "element anchor" else spec.pivot, doc.anchors, anchorPath,
                onChange = { r -> set(fx.copy(anchor = r), false) },
                onPlace = { onPlace(Placing(Placing.Kind.EFFECT_ANCHOR, anchorPath, "${spec.label} pivot")) },
                onNewAnchor = {
                    val id = vm.addAnchor("${spec.label} pivot", scene = false)
                    vm.edit { d -> Props.setAnchorRef(d, anchorPath, fx.anchor.copy(mode = com.subspace.stickerlab.data.AnchorMode.NAMED, anchorId = id)) }
                },
                onEffectMenu = host?.let { h -> { h.open(Props.motionFx(el.id, spec.name)) } },
            )
        }
    }
}

// ---- Transform and Sticker tabs -------------------------------------------------------------

/** Open / closed foldouts by key (kept while switching tabs and elements). */
private val foldouts = mutableStateMapOf<String, Boolean>()

/** A titled section that opens and closes by tapping its title. */
@Composable
fun Foldout(key: String, title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    val open = foldouts[key] ?: true
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp).height(36.dp).clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .clickable { foldouts[key] = !open }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(title, Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, if (open) "Close" else "Open", Modifier.size(20.dp))
    }
    if (open) Column(Modifier.fillMaxWidth().padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
}

/** The three ways to edit an element on the preview (drag on it). */
@Composable
fun TransformModes(current: Placing.Kind?, onPick: (Placing.Kind) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(
            Triple(Placing.Kind.ELEMENT, "Move", Icons.Filled.OpenWith),
            Triple(Placing.Kind.ELEMENT_ROTATE, "Rotate", Icons.Filled.Rotate90DegreesCw),
            Triple(Placing.Kind.ELEMENT_SCALE, "Scale", Icons.Filled.PhotoSizeSelectLarge),
        ).forEach { (k, label, icon) ->
            FilterChip(
                current == k, { onPick(k) },
                label = { Text(label, fontSize = 12.sp) },
                leadingIcon = { Icon(icon, null, Modifier.size(16.dp)) },
                modifier = Modifier.height(32.dp),
            )
        }
    }
}

/** Transform tab: where the element sits (X / Y, scale, rotation), edited by sliders or on the preview. */
@Composable
fun TransformPanel(ui: EditorUi, vm: EditorViewModel, onPlace: (Placing?) -> Unit, middle: @Composable () -> Unit = {}) {
    val el = ui.selected ?: return NoElement()
    val doc = ui.doc
    val parent = doc.element(el.parentId)
    val space = doc.spaceParent(el)
    if (el.kind == ElementKind.BACKGROUND) {
        Hint("A background always fills the whole frame: it has no position. Its pattern is set below.")
    } else if (el.kind == ElementKind.FOLDER) {
        Hint(
            "A folder only organizes: it has no position of its own; its content keeps the coordinate system of " +
                (space?.let { "\"${it.name}\"" } ?: "the frame") + ". To move things together, use an Empty instead (drag the elements onto it in Layers).",
        )
    } else {
        Foldout("transform", "Transform", Icons.Filled.OpenWith) {
            val active = ui.placing?.takeIf { it.id == el.id && it.kind.isElement }?.kind
            TransformModes(active) { k ->
                if (k == active) onPlace(null) else { vm.commit(); onPlace(Placing(k, el.id, el.name.ifBlank { el.kind.label })) }
            }
            Hint(if (active == null) "Pick a mode, then drag on the preview." else "Drag on the preview: " + when (active) {
                Placing.Kind.ELEMENT_ROTATE -> "turn around the element's center."
                Placing.Kind.ELEMENT_SCALE -> "away from the center = bigger, toward it = smaller."
                else -> "the element goes where your finger is."
            })
            Props.transformSpecs.filter { it.key in TRANSFORM_KEYS }.forEach { spec ->
                val path = Props.transform(el.id, spec.key)
                ParamControl(spec, Props.number(doc, path) ?: spec.default, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path)
            }
        }
    }
    // the Sticker foldout sits right under Transform
    middle()
    if (el.kind != ElementKind.FOLDER && el.kind != ElementKind.BACKGROUND) {
        Foldout("pivot", "Anchor" + if (el.pivot.on) " (own)" else "", Icons.Filled.MyLocation) {
            PivotSection(el, ui, vm, onPlace)
        }
    }
    if (parent != null) {
        Foldout("parent", "Parent: ${parent.name.ifBlank { parent.kind.label }}", Icons.Filled.Layers) {
            if (space != null && el.kind != ElementKind.FOLDER) {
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
            ZOffsetRow(el.z, parent.name.ifBlank { parent.kind.label }) { vm.setZ(el.id, it) }
        }
    }
}

private val TRANSFORM_KEYS = setOf("x", "y", "scale", "rotation")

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
            modifier = Modifier.height(28.dp),
        )
        listOf("Center" to (0f to 0f), "Bottom" to (0f to 1f), "Top" to (0f to -1f), "Left" to (-1f to 0f), "Right" to (1f to 0f)).forEach { (n, p) ->
            FilterChip(false, { vm.setPivotAt(el.id, p.first, p.second) }, label = { Text(n, fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
        }
    }
    CompactSlider("Anchor X", pv.x, -0.75f..0.75f, 0f, { v -> vm.setPivot(el.id, true, v, pv.y, live = true) }, vm::commit, "%+.2f")
    CompactSlider("Anchor Y", pv.y, -0.75f..0.75f, 0f, { v -> vm.setPivot(el.id, true, pv.x, v, live = true) }, vm::commit, "%+.2f")
}

/** Sticker tab: name, size, opacity and what the element is made of (picture, particles, bundle). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ElementPanel(ui: EditorUi, vm: EditorViewModel, imageThumbs: Map<String, ImageBitmap>, onColor: ColorOpener, onPlace: (Placing) -> Unit, onImport: MediaImporter = {}) {
    val el = ui.selected ?: return NoElement()
    val doc = ui.doc
    Foldout("element", el.kind.label, Icons.Filled.Tune) {
        var name by remember(el.id) { mutableStateOf(el.name) }
        OutlinedTextField(
            name, { name = it; vm.editSel(live = true) { e -> e.copy(name = it) } },
            singleLine = true, label = { Text("Name (${el.kind.label})") },
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyMedium,
        )
        Props.transformSpecs.filter { it.key !in TRANSFORM_KEYS }.forEach { spec ->
            if (spec.key == "size" && el.kind != ElementKind.STICKER) return@forEach
            val path = Props.transform(el.id, spec.key)
            ParamControl(spec, Props.number(doc, path) ?: spec.default, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path)
        }
        if (el.kind.draws) {
            Text("Blend mode", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                com.subspace.stickerlab.data.ElementBlend.entries.forEach { b ->
                    FilterChip(el.blend == b, { vm.editSel { it.copy(blend = b) } }, label = { Text(b.label, fontSize = 10.sp) }, modifier = Modifier.height(26.dp))
                }
            }
        }
        if (el.placeholder) Hint("Placeholder from a prefab: pick a picture below (or add a sticker in Layers).")
        if (el.kind == ElementKind.STICKER) {
            SectionDivider()
            val imgPath = Props.image(el.id)
            val isInput = doc.inputs.any { it.path == imgPath }
            val linkFrom = doc.links.lastOrNull { it.enabled && it.kind == com.subspace.stickerlab.data.LinkKind.IMAGE && it.target == imgPath }
                ?.let { doc.element(Props.elementOf(it.source)) }
            val setImage: (String) -> Unit = { n -> vm.edit { d -> d.updateElement(el.id) { it.copy(image = n, placeholder = false) } } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Picture" + if (isInput) " ✎" else "", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp).weight(1f))
                FilterChip(isInput, { vm.toggleInput(imgPath) }, label = { Text("Input field", fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
            }
            PicturePicker(el.image, imageThumbs, enabled = linkFrom == null, onPick = setImage, onImport = { onImport(setImage) })
            val others = doc.elements.filter { it.isSticker && it.id != el.id }
            if (others.isNotEmpty()) {
                Text("Same picture as", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(linkFrom == null, { vm.linkImage(el.id, null) }, label = { Text("Own picture", fontSize = 10.sp) }, modifier = Modifier.height(26.dp))
                    others.forEach { o ->
                        FilterChip(
                            linkFrom?.id == o.id, { vm.linkImage(el.id, o.id) },
                            label = { Text(o.name.ifBlank { o.kind.label }, fontSize = 10.sp, maxLines = 1) }, modifier = Modifier.height(26.dp),
                        )
                    }
                }
                if (linkFrom != null) Hint("Linked: shows the picture of \"${linkFrom.name}\" and changes with it.")
            }
        }
    }
    if (el.kind == ElementKind.PARTICLES) {
        SectionDivider()
        ParticlesSection(el, doc, vm, imageThumbs, onColor)
    }
    if (el.kind == ElementKind.FX_BUNDLE) {
        SectionDivider()
        BundleSection(el, doc, vm)
    }
    if (el.kind == ElementKind.BACKGROUND) {
        Foldout("background", "Background", Icons.Filled.Wallpaper) { BackgroundPanel(el, vm, onColor) }
    }
    if (el.kind == ElementKind.GROUP) {
        Hint("An Empty is an invisible placeholder: everything inside it moves, turns, scales and fades with it, its motion included. Shown as a cross on the preview while selected.")
    }
    if (!el.kind.draws) Hint("Opacity multiplies into everything inside.")
}

/** Settings of an FX Bundle: what it reaches, and a list of what it reaches right now. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BundleSection(el: Element, doc: AnimDoc, vm: EditorViewModel) {
    val b = el.bundle
    fun set(f: (BundleSettings) -> BundleSettings) = vm.editSel { it.copy(bundle = f(it.bundle)) }
    Text("FX Bundle applies to", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 4.dp)) {
        BundleTarget.entries.forEach { t ->
            FilterChip(b.target == t, { set { it.copy(target = t) } }, label = { Text(t.label, fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 4.dp)) {
        Text("Only", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterVertically))
        BundleFilter.entries.forEach { f ->
            FilterChip(b.only == f, { set { it.copy(only = f) } }, label = { Text(f.label, fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
        }
    }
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

private val EMISSION = listOf("count", "cycles", "life", "seed", "emitter", "emitW", "emitH")
private val MOVEMENT = listOf("direction", "spread", "speed", "speedVar", "gravity", "drag", "noise", "noiseFreq", "alignToMotion", "stretch")
private val LOOK = listOf("size", "sizeVar", "sizeStart", "sizeEnd", "fadeIn", "fadeOut", "falloff", "opacity", "spin", "spinVar", "softness", "additive", "clipToFrame")
private val COLOR = listOf("colorMode", "hueVar")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParticlesSection(el: Element, doc: AnimDoc, vm: EditorViewModel, imageThumbs: Map<String, ImageBitmap>, onColor: ColorOpener) {
    PanelTitle("Particle system", Icons.Filled.Grain, Props.particlesAll(el.id))
    Text("Ready-made", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ParticleSpecs.PRESETS.forEach { (name, values) ->
            FilterChip(
                selected = false,
                onClick = {
                    val cols = ParticleSpecs.PRESET_COLORS[name]?.let { (a, b) -> mapOf("a" to a, "b" to b) }
                    vm.editSel { it.copy(particles = values, particleColors = cols ?: it.particleColors) }
                },
                label = { Text(name, fontSize = 11.sp) }, modifier = Modifier.height(28.dp),
            )
        }
    }
    @Composable
    fun params(title: String, keys: List<String>) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
        keys.forEach { k ->
            val spec = ParticleSpecs.param(k) ?: return@forEach
            if (k == "emitW" || k == "emitH") {
                val em = el.particle("emitter").roundToInt()
                if (em == 0 || em == 5 || (k == "emitH" && em == 1)) return@forEach
            }
            val path = Props.particle(el.id, k)
            ParamControl(spec, el.particle(k), { v -> vm.editSel(live = true) { it.copy(particles = it.particles + (k to v)) } }, vm::commit, path)
        }
    }
    params("Emission", EMISSION)
    // the particle: a shape or a sticker of the scene
    val shape = ParticleSpecs.param("shape")!!
    ParamControl(shape, el.particle("shape"), { v -> vm.editSel { it.copy(particles = it.particles + ("shape" to v)) } }, {}, Props.particle(el.id, "shape"))
    if (el.particle("shape").roundToInt() == ParticleSpecs.SHAPE_STICKER) {
        val stickers = doc.elements.filter { it.kind == ElementKind.STICKER }
        if (stickers.isEmpty()) Hint("Add a sticker to the scene to use it as the particle.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            stickers.forEach { s ->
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
        Hint("Hide the sticker itself (eye in Layers) if only the particles should show it.")
    }
    params("Movement", MOVEMENT)
    params("Look & falloff", LOOK)
    params("Color", COLOR)
    ParticleSpecs.colors.forEach { cs ->
        val path = Props.particleColor(el.id, cs.key)
        ColorRow(
            cs.label, el.particleColor(cs.key), PATTERN_COLORS,
            onPick = { v -> vm.editSel { it.copy(particleColors = it.particleColors + (cs.key to v)) } },
            onCustom = { onColor(cs.label, path, PATTERN_COLORS) }, propPath = path,
        )
    }
    Hint(
        "Loops exactly: every particle is born once per cycle at its own phase, and a system runs a whole number of " +
            "cycles (Repeats) per loop; random values only change with the cycle, so the last frame meets the first. " +
            "Effects of a particle system work on the whole frame (Global), relative to the system, or on every particle (Effects tab).",
    )
}

// ---- Background -----------------------------------------------------------------------------

/** Element tab: a Background's pattern, colors and movement. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackgroundPanel(el: Element, vm: EditorViewModel, onColor: ColorOpener) {
    val b = el.pattern
    val id = el.id
    val set: (BackdropSettings.() -> BackdropSettings) -> Unit = { f -> vm.update { d -> d.updateElement(id) { it.copy(pattern = it.pattern.f()) } } }
    val edit: (BackdropSettings.() -> BackdropSettings) -> Unit = { f -> vm.edit { d -> d.updateElement(id) { it.copy(pattern = it.pattern.f()) } } }
    val commit = vm::commit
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
        ColorRow(if (twoColors) "Color 1" else "Color", b.colorA, PATTERN_COLORS, onPick = { v -> edit { copy(colorA = v) } }, onCustom = { onColor("Background color 1", Props.bgColor(id, "a"), PATTERN_COLORS) }, propPath = Props.bgColor(id, "a"))
    }
    if (twoColors) {
        ColorRow("Color 2", b.colorB, PATTERN_COLORS, onPick = { v -> edit { copy(colorB = v) } }, onCustom = { onColor("Background color 2", Props.bgColor(id, "b"), PATTERN_COLORS) }, propPath = Props.bgColor(id, "b"))
    }
    if (b.pattern != Pattern.SOLID) {
        CompactSlider("Speed", b.speed.toFloat(), -4f..4f, DEF_BACKDROP.speed.toFloat(), { v -> set { copy(speed = v.roundToInt()) } }, commit, "%.0f×", icon = Icons.Filled.Speed, track = LabTracks.Speed, propPath = Props.bg(id, "speed"))
    }
    if (b.pattern !in listOf(Pattern.SOLID, Pattern.FLASH)) {
        CompactSlider("Size", b.scale, 0f..1f, DEF_BACKDROP.scale, { v -> set { copy(scale = v) } }, commit, icon = Icons.Filled.PhotoSizeSelectLarge, track = Tracks.Width, propPath = Props.bg(id, "scale"))
        CompactSlider("Angle", b.angle, 0f..180f, DEF_BACKDROP.angle, { v -> set { copy(angle = v) } }, commit, "%.0f°", icon = Icons.Filled.Straighten, track = LabTracks.Angle, propPath = Props.bg(id, "angle"))
    }
    CompactSlider("Pattern opacity", b.opacity, 0f..1f, DEF_BACKDROP.opacity, { v -> set { copy(opacity = v) } }, commit, icon = Icons.Filled.Opacity, track = Tracks.Overlay, propPath = Props.bg(id, "opacity"))
    Hint(
        "Fills the whole frame where it sits in Layers (new ones go to the bottom), so the GIF is no longer transparent. " +
            "Add FX to it like to any element; more ready-made ones are in Prefabs › Backgrounds.",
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
