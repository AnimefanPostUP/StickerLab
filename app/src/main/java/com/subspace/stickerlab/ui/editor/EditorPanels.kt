package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
fun MotionPanel(ui: EditorUi, vm: EditorViewModel, onPlace: (Placing) -> Unit) {
    val el = ui.selected ?: return NoElement()
    if (el.kind == ElementKind.FOLDER) { Hint("Folders don't move. Put the elements into an Empty (Layers › ⋮) to animate them together."); return }
    if (el.kind == ElementKind.FX_BUNDLE) Hint("This motion is added to what the bundle reaches (see Element tab).")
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
    MotionSpecs.all.forEach { spec -> FxBlock(spec, el, doc, vm, onPlace) }
    Hint(
        "Tap a name to switch that motion on / off; effects combine. Every motion repeats a whole number " +
            "of times per loop, so the GIF loops seamlessly. Negative = other direction. Each motion turns about " +
            "its anchor: the default point, a named anchor (Anchors tab) or an own point tapped on the preview.",
    )
}

@Composable
private fun FxBlock(spec: MotionSpec, el: Element, doc: AnimDoc, vm: EditorViewModel, onPlace: (Placing) -> Unit) {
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
            val anchorPath = Props.motionAnchor(el.id, spec.name)
            val host = LocalPropHost.current
            AnchorRow(
                "Pivot", fx.anchor, spec.pivot, doc.anchors, anchorPath,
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

// ---- Element (transform, particles) ---------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ElementPanel(ui: EditorUi, vm: EditorViewModel, imageThumbs: Map<String, ImageBitmap>, onColor: ColorOpener, onPlace: (Placing) -> Unit) {
    val el = ui.selected ?: return NoElement()
    val doc = ui.doc
    var name by remember(el.id) { mutableStateOf(el.name) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            name, { name = it; vm.editSel(live = true) { e -> e.copy(name = it) } },
            singleLine = true, label = { Text(el.kind.label) },
            modifier = Modifier.weight(1f).padding(end = 6.dp),
            textStyle = MaterialTheme.typography.bodyMedium,
        )
        if (el.kind.hasSpace) FilledTonalButton(
            onClick = { vm.commit(); onPlace(Placing(Placing.Kind.ELEMENT, el.id, "Position of ${el.name}")) },
            modifier = Modifier.height(36.dp),
        ) {
            Icon(Icons.Filled.OpenWith, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Move", fontSize = 12.sp)
        }
    }
    val parent = doc.element(el.parentId)
    val space = doc.spaceParent(el)
    if (el.kind == ElementKind.FOLDER) {
        Hint(
            "A folder only organizes: its content keeps the coordinate system of " +
                (space?.let { "\"${it.name}\"" } ?: "the frame") + ". Hiding or fading the folder hides / fades all of it. " +
                "To move things together, use an Empty instead (Layers › ⋮ › Put into new Empty).",
        )
    } else if (space != null) {
        Hint(
            "Lives in the coordinate system of \"${space.name}\"" + (if (parent != null && parent.id != space.id) " (through folder \"${parent.name}\")" else "") +
                ": X / Y are relative to it (0.5 / 0.5 = on its origin) and it moves, turns and scales with it as switched here.",
        )
        val tr = el.transform
        FollowRow(tr.followMove, tr.followScale, tr.followRotate, "Takes over its") { mv, sc, rt ->
            vm.editSel { it.copy(transform = it.transform.copy(followMove = mv, followScale = sc, followRotate = rt)) }
        }
    }
    if (parent != null) {
        CompactToggle("Drawn behind \"${parent.name}\"", el.behindParent) { v -> vm.editSel { it.copy(behindParent = v) } }
    }
    Props.transformSpecs.forEach { spec ->
        if (spec.key == "size" && el.kind != ElementKind.STICKER) return@forEach
        if (el.kind == ElementKind.FOLDER && spec.key != "opacity") return@forEach
        val path = Props.transform(el.id, spec.key)
        ParamControl(spec, Props.number(doc, path) ?: spec.default, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path)
    }
    if (el.placeholder) Hint("Placeholder from a prefab: pick a picture below (or add a sticker in Layers).")
    if (el.kind == ElementKind.STICKER && (imageThumbs.size > 1 || el.placeholder)) {
        SectionDivider()
        Text("Picture", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            imageThumbs.forEach { (n, img) ->
                val sel = el.image == n
                Image(
                    img, n,
                    Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                        .border(if (sel) 2.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else Color.Gray, RoundedCornerShape(8.dp))
                        .clickable { vm.editSel { it.copy(image = n, placeholder = false) } },
                    contentScale = ContentScale.Fit,
                )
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

// ---- Key ------------------------------------------------------------------------------------

@Composable
fun KeyPanel(ui: EditorUi, vm: EditorViewModel, onCustom: () -> Unit, onEyedrop: () -> Unit) {
    val el = ui.selected ?: return NoElement()
    if (el.kind != ElementKind.STICKER) { Hint("The color key works on stickers."); return }
    val k = el.key
    val set: (KeySettings.() -> KeySettings) -> Unit = { f -> vm.editSel(live = true) { it.copy(key = it.key.f()) } }
    val commit = vm::commit
    CategoryHeader("Color key (${el.name})", Icons.Filled.FormatColorReset, k.on) { on -> vm.editSel { it.copy(key = it.key.copy(on = on)) } }
    ColorRow(
        "Key color", k.colorArgb, KEY_COLORS,
        onPick = { v -> vm.editSel { it.copy(key = it.key.copy(colorArgb = v, on = true)) } },
        onCustom = onCustom,
        onEyedropper = onEyedrop,
        propPath = Props.keyColor(el.id),
    )
    CompactSlider("Tolerance", k.tolerance, 0f..1f, DEF_KEY.tolerance, { v -> set { copy(tolerance = v, on = true) } }, commit, icon = Icons.Filled.Opacity, track = Tracks.Tolerance, propPath = Props.key(el.id, "tolerance"))
    CompactSlider("Softness", k.softness, 0f..1f, DEF_KEY.softness, { v -> set { copy(softness = v, on = true) } }, commit, icon = Icons.Filled.BlurOn, track = Tracks.Softness, propPath = Props.key(el.id, "softness"))
    SectionDivider()
    CompactToggle("Only connected to the outside (keeps white eyes etc.)", k.contiguous) { v ->
        vm.editSel { it.copy(key = it.key.copy(contiguous = v)) }
    }
    CompactToggle("Invert: keep only the key color", k.invert) { v -> vm.editSel { it.copy(key = it.key.copy(invert = v)) } }
    Hint(
        "Removes a color: StickerCreator's white border, a green screen, a paper background. A Pattern effect " +
            "with the area \"Keyed area\" fills the removed part with a moving pattern (e.g. a rainbow border).",
    )
}

// ---- Backdrop -------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackdropPanel(doc: AnimDoc, vm: EditorViewModel, onColor: ColorOpener) {
    val b = doc.backdrop
    val set: (BackdropSettings.() -> BackdropSettings) -> Unit = { f -> vm.update { it.copy(backdrop = it.backdrop.f()) } }
    val edit: (BackdropSettings.() -> BackdropSettings) -> Unit = { f -> vm.edit { it.copy(backdrop = it.backdrop.f().copy(on = true)) } }
    val commit = vm::commit
    CategoryHeader("Backdrop", Icons.Filled.Wallpaper, b.on) { on -> vm.edit { it.copy(backdrop = it.backdrop.copy(on = on)) } }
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
        ColorRow(if (twoColors) "Color 1" else "Color", b.colorA, PATTERN_COLORS, onPick = { v -> edit { copy(colorA = v) } }, onCustom = { onColor("Backdrop color 1", Props.backdropColor("a"), PATTERN_COLORS) }, propPath = Props.backdropColor("a"))
    }
    if (twoColors) {
        ColorRow("Color 2", b.colorB, PATTERN_COLORS, onPick = { v -> edit { copy(colorB = v) } }, onCustom = { onColor("Backdrop color 2", Props.backdropColor("b"), PATTERN_COLORS) }, propPath = Props.backdropColor("b"))
    }
    if (b.pattern != Pattern.SOLID) {
        CompactSlider("Speed", b.speed.toFloat(), -4f..4f, DEF_BACKDROP.speed.toFloat(), { v -> set { copy(speed = v.roundToInt(), on = true) } }, commit, "%.0f×", icon = Icons.Filled.Speed, track = LabTracks.Speed, propPath = Props.backdrop("speed"))
    }
    if (b.pattern !in listOf(Pattern.SOLID, Pattern.FLASH)) {
        CompactSlider("Size", b.scale, 0f..1f, DEF_BACKDROP.scale, { v -> set { copy(scale = v, on = true) } }, commit, icon = Icons.Filled.PhotoSizeSelectLarge, track = Tracks.Width, propPath = Props.backdrop("scale"))
        CompactSlider("Angle", b.angle, 0f..180f, DEF_BACKDROP.angle, { v -> set { copy(angle = v, on = true) } }, commit, "%.0f°", icon = Icons.Filled.Straighten, track = LabTracks.Angle, propPath = Props.backdrop("angle"))
    }
    CompactSlider("Opacity", b.opacity, 0f..1f, DEF_BACKDROP.opacity, { v -> set { copy(opacity = v, on = true) } }, commit, icon = Icons.Filled.Opacity, track = Tracks.Overlay, propPath = Props.backdrop("opacity"))
    Hint(
        "Fills the whole frame behind every element (the GIF is then not transparent). For a pattern on a sticker " +
            "or in its keyed-out area, add a Pattern effect to it (Effects tab).",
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
