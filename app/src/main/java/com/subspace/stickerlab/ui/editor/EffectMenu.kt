package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PanoramaFishEye
import androidx.compose.material.icons.filled.FilterAlt
import com.subspace.stickerlab.ui.common.EditorButton
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.ArrowDropDown
import com.subspace.stickerlab.ui.common.navTab
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.typeAboveKeyboard
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Code
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Water
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Icecream
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Cyclone
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Hive
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material.icons.filled.TagFaces
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.BorderStyle
import androidx.compose.material.icons.filled.Polyline
import androidx.compose.material.icons.filled.BorderOuter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.TextRotationAngleup
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.ClipEntry
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.FxCat
import com.subspace.stickerlab.data.FxPage
import com.subspace.stickerlab.data.BgPages
import com.subspace.stickerlab.data.FxCategories
import com.subspace.stickerlab.data.FxTab
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.SharedFx
import com.subspace.stickerlab.ui.common.SettingBundle
import com.subspace.stickerlab.ui.common.SettingBundles
import com.subspace.stickerlab.ui.common.SettingPart
import com.subspace.stickerlab.data.EffectSpace
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.ui.common.HueRow
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.LocalPropHost

/**
 * The visual effects of the selected element: a stack of modifiers (any kind, several of a
 * kind), listed like Layers: the bottom one is applied first, the top one last. Each has on / off, order, blend mode, opacity, "only on the
 * shape", its values, colors, text and anchor, and a popup to copy / paste / link it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EffectMenu(
    ui: EditorUi,
    vm: EditorViewModel,
    effectSlot: List<ClipEntry>,
    onAdd: () -> Unit,
    onColor: ColorOpener,
    onPlace: (Placing) -> Unit,
    /** Opens the speed curve builder for an effect ("fx:<id>"). */
    onTiming: (String) -> Unit = {},
    /** Opens (or closes) the small variant of an effect's property panel ([EffectPropertyPopup]). */
    onPopup: (String, androidx.compose.ui.geometry.Rect?) -> Unit = { _, _ -> },
    /** The same for an effect of another element (several are selected): the element and the effect. */
    onPopupOf: (String, String, androidx.compose.ui.geometry.Rect?) -> Unit = { _, _, _ -> },
) {
    if (ui.several.isNotEmpty()) return MultiEffectMenu(ui, vm, onColor, onPlace, onTiming, onPopupOf)
    val el = ui.selected ?: return NoElement()
    if (!el.kind.draws && el.kind != ElementKind.FX_BUNDLE && el.kind != ElementKind.CAMERA) {
        if (!com.subspace.stickerlab.data.RenderSteps.has(el.kind)) { Hint("A ${el.kind.label} holds no picture: add effects to the elements it acts on."); return }
        if (el.renderStep == com.subspace.stickerlab.data.RenderStep.OWN) {
            Hint("${el.kind.label}s hold no picture. Their effects can go over everything inside, drawn into one picture first. (Or add effects to the elements inside, or put an FX Bundle in it for one on each.)")
            androidx.compose.material3.FilledTonalButton(onClick = { vm.editSel { it.copy(renderStep = com.subspace.stickerlab.data.RenderStep.CHILDREN) } }, modifier = Modifier.fillMaxWidth()) { Text("Effects over its children", fontSize = 12.sp) }
            return
        }
    }
    val host = LocalPropHost.current
    // the master switch (tap the Effects tab again): each effect keeps its own on / off meanwhile
    if (!el.fxOn) Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Hint("All effects of this element are switched off (tap the Effects tab to switch them on again). Each keeps its own on / off.") }
        androidx.compose.material3.TextButton(onClick = { vm.editSel { it.copy(fxOn = true) } }) { Text("Switch on", fontSize = 12.sp) }
    }
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        // what the list is and its clipboard over one bracket, what is written as nodes or code over another
        ButtonGroup(ACT_COPY) {
            GroupButton { com.subspace.stickerlab.ui.common.InfoButton(
                when (el.kind) {
                    ElementKind.CAMERA -> "Camera effects work on the finished picture (everything the camera sees, like a filter on the output), after every element's own effects. Shown with the camera view on and in the export.\n\n"
                    ElementKind.FX_BUNDLE -> "These effects are added to every element the bundle reaches (${el.bundle.target.label.lowercase()}, see Element tab).\n\n"
                    else -> ""
                } + "Effects are modifiers: add as many as you like (also several of one kind). " +
                    "The list reads like Layers: the bottom effect is applied first, right on the element, and each one above " +
                    "works on the result below it, so the top one is applied last (on top of all the others).\n\n" +
                    "Change the order with the arrows or drag an effect by its handle (⠿). The + on an effect's bar adds one right under it. " +
                    "Tap the blend mode on the bar to pick how the effect is mixed in. Copy effects to other elements with ⋮ or the copy button.\n\n" +
                    "Pack (in ⋮ beside +, or an effect's own ⋮) moves the effects into an FX Bundle under the element.",
            ) }
            GroupButton { MiniButton(Icons.Filled.ContentCopy, "Copy all effects", enabled = el.mods.isNotEmpty(), tint = ACT_COPY) { vm.copyAllEffects(el.id) } }
            val latest = effectSlot.firstOrNull()
            GroupButton { MiniButton(Icons.Filled.ContentPaste, "Paste effects as new", enabled = latest != null, tint = ACT_COPY) { latest?.let { vm.pasteEffectsAsNew(it, el.id) } } }
        }
        Spacer(Modifier.weight(1f))
        // one button for all cards: folds them, or unfolds them when all are folded already
        com.subspace.stickerlab.ui.common.Folds.Init()
        val cardKeys = el.mods.filter { it.type != EffectType.BEND }.map { "fx/${el.id}/${it.id}" }
        val anyOpen = cardKeys.any { com.subspace.stickerlab.ui.common.Folds.isOpen(it, default = false) }
        Box(Modifier.height(32.dp), contentAlignment = Alignment.Center) { BubbleSwitch(com.subspace.stickerlab.ui.common.SliderLook.bubbles) { v -> vm.appPrefs.update { it.copy(bubbleSliders = v) } } }
        GroupButton {
            MiniButton(if (anyOpen) Icons.Filled.KeyboardDoubleArrowUp else Icons.Filled.KeyboardDoubleArrowDown, if (anyOpen) "Fold all effects" else "Unfold all effects", enabled = cardKeys.isNotEmpty()) {
                com.subspace.stickerlab.ui.common.setFolds(cardKeys, !anyOpen)
            }
        }
        Spacer(Modifier.weight(1f))
        val openNodes = LocalNodeEditor.current
        var importing by remember { mutableStateOf(false) }
        // adding, at the right end: one written as nodes or code, and one effect (outermost)
        ButtonGroup(ADD_GREEN) {
            var making by remember { mutableStateOf(false) }
            GroupButton(40.dp, onClick = { making = true }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AccountTree, "Add a node system or a shader", Modifier.size(17.dp), tint = ADD_GREEN)
                    Text("▾", fontSize = 10.sp, color = ADD_GREEN)
                }
                androidx.compose.material3.DropdownMenu(making, { making = false }) {
                    // a Node effect straight away, its editor opened
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Node system", fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Filled.AccountTree, null, Modifier.size(18.dp)) },
                        onClick = {
                            making = false
                            vm.addMod(EffectType.NODE_FX)
                            vm.ui.value.selected?.mods?.lastOrNull { it.type == EffectType.NODE_FX }?.let { nm -> openNodes?.invoke(el.id, nm.id) }
                        },
                    )
                    // a Shadertoy-style shader, imported with its settings (docs/shader-import.md)
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Shader code (GLSL)", fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Filled.Code, null, Modifier.size(18.dp)) },
                        onClick = { making = false; importing = true },
                    )
                }
            }
            GroupButton(44.dp, onClick = { vm.insertBelow = null; onAdd() }) { Icon(Icons.Filled.Add, "Add an effect", Modifier.size(20.dp), tint = ADD_GREEN) }
        }
        // last on the bar: all effects as one: copy / paste / link, Pack (as the Motion tab's ⋮)
        if (host != null) MiniButton(Icons.Filled.MoreVert, "${el.name.ifBlank { el.kind.label }}: all effects (copy / paste / link / pack)") {
            host.open(Props.effectsAll(el.id))
        }
        if (importing) ShaderImportDialog(onAdd = { vm.addShader(it); importing = false }, onDismiss = { importing = false })
    }
    if (el.mods.isEmpty()) {
        Hint("No effects yet: tap +.")
    }
    // Bones are set in their own tab (they stay in the stack: the effects after them see the bent picture).
    // Shown like Layers: the last one applied on top, the first one at the bottom.
    val shown = el.mods.filter { it.type != EffectType.BEND }.asReversed()
    // a Background starts empty: its first drawn effect has nothing to blend with inside the
    // element, so its blend chip shows and sets the Background's own blend over the scene instead
    // (the effect's stored blend stays untouched). Not a Mask border: that one does cut below.
    val sceneMixId = sceneMixId(el)
    // dragging an effect by its handle (down the list = earlier in the stack)
    val cards = remember { CardDrag() }
    shown.forEachIndexed { i, m ->
        androidx.compose.runtime.key(m.id) {
            DragCard(
                cards, m.id, el.id, shown.map { it.id }, vm, canTake = { vm.canTakeMod(it, m) },
                onSwap = { down -> vm.moveMod(m.id, up = down, live = true) },
                onDrop = { to -> if (to != null) vm.moveEffectToElement(el.id, m.id, to) else vm.commit() },
            ) { handle ->
                EffectCard(
                    m, i, shown.size, el.id, el.kind == ElementKind.PARTICLES, ui, vm, onColor, onPlace,
                    onMenu = { host?.open(Props.mod(el.id, m.id)) }, onTiming = { onTiming("fx:${m.id}") }, dragHandle = handle,
                    sceneBlend = if (m.id == sceneMixId) sceneBlendOf(el, m) else null,
                    onAddBelow = onAdd,
                    onPopup = { onPopup(m.id, it) },
                )
            }
        }
    }
    if (shown.size != el.mods.size) Hint("This element has Bones: they are set in the Bones tab.")
}

/** The effect of a Background whose blend chip sets the Background's own blend over the scene; null: none. */
private fun sceneMixId(el: com.subspace.stickerlab.data.Element): String? = if (el.kind != ElementKind.BACKGROUND || el.pattern.on) null else
    el.mods.firstOrNull { it.on && !it.type.isText && !com.subspace.stickerlab.anim.ScreenDefault.on(it, el) }
        ?.takeIf { it.type != EffectType.BEND && it.blend != ModBlend.MASK }?.id

/** Orange: effects made of nodes or shader code. */
internal val CODE_ORANGE = Color(0xFFF08A24)

/** A bracket in [color] along the bottom: what it spans belongs together. */
internal fun Modifier.bracket(color: Color): Modifier = drawBehind {
    val w = 1.5.dp.toPx(); val x = w / 2 + 1.dp.toPx(); val b = size.height - w / 2; val t = b - 4.dp.toPx(); val c = 3.dp.toPx()
    val p = androidx.compose.ui.graphics.Path().apply {
        moveTo(x, t); lineTo(x, b - c); quadraticTo(x, b, x + c, b)
        lineTo(size.width - x - c, b); quadraticTo(size.width - x, b, size.width - x, b - c); lineTo(size.width - x, t)
    }
    drawPath(p, color, style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round))
}

/** Buttons that belong together ([GroupButton]s): a [bracket] in their [color] under them. */
@Composable
internal fun ButtonGroup(color: Color, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(Modifier.bracket(color).padding(bottom = 7.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), content = content)
}

/** A button of a [ButtonGroup], without a box of its own; [onClick]: the whole of it is the button. */
@Composable
internal fun GroupButton(width: androidx.compose.ui.unit.Dp = 28.dp, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) = Box(
    Modifier.size(width = width, height = 30.dp).clip(RoundedCornerShape(8.dp))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    contentAlignment = Alignment.Center,
) { content() }

/** Green: adding something. */
val ADD_GREEN = Color(0xFF3DBB6A)

/** Light orange: the chip of a Background's first drawn effect, which sets the Background's blend over the scene. */
private val SCENE_BLEND_ORANGE = Color(0xFFFFB74D)

/** How long an effect's drag handle has to be held before it drags (with the Hold to drag setting). */
internal const val HANDLE_HOLD_MS = 150L

/**
 * A drag that starts once the finger was held still for [holdMs] (0 = right away, like
 * detectDragGestures). Moving past the touch slop before then leaves the gesture to the scrolling list.
 */
internal suspend fun androidx.compose.ui.input.pointer.PointerInputScope.detectHandleDrag(
    holdMs: Long,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onDrag: (androidx.compose.ui.input.pointer.PointerInputChange, androidx.compose.ui.geometry.Offset) -> Unit,
) {
    if (holdMs <= 0L) {
        detectDragGestures(onDragStart = { onDragStart() }, onDragEnd = onDragEnd, onDragCancel = onDragCancel, onDrag = onDrag)
        return
    }
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        // null = the time ran out with the finger still down and still: the drag starts
        val gaveUp = withTimeoutOrNull(holdMs) {
            var lost = false
            while (!lost) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                lost = c == null || !c.pressed || c.isConsumed || (c.position - down.position).getDistance() > viewConfiguration.touchSlop
            }
            true
        }
        if (gaveUp == true) return@awaitEachGesture
        onDragStart()
        val done = drag(down.id) { c ->
            val d = c.position - c.previousPosition
            onDrag(c, d)
            c.consume()
        }
        if (done) onDragEnd() else onDragCancel()
    }
}

/** A button in the row under an effect's title: a thin strip to look at, the whole row's height to touch; they share the row's whole width. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun androidx.compose.foundation.layout.RowScope.BarButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier = Modifier, enabled: Boolean = true, tint: Color = Color.Unspecified, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Box(
        modifier.weight(1f).height(BAR_ROW).clip(RoundedCornerShape(6.dp)).combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center,
    ) {
        val ink = tint.takeOrElse { MaterialTheme.colorScheme.onSurfaceVariant }.copy(alpha = if (enabled) 1f else 0.38f)
        Box(
            Modifier.padding(horizontal = 1.dp).fillMaxWidth().height(BAR_ROW - 8.dp).clip(RoundedCornerShape(5.dp)).background(ink.copy(alpha = if (enabled) 0.12f else 0.05f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, label, Modifier.size(16.dp), tint = ink) }
    }
}

/** Under a folded effect's title: the same icon as unfolded on a tag whose tip reaches the card's bottom edge ([CARD_FOOT] under the button), at the gap to the next card. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.GapAddButton(label: String, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.primary
    val tag = remember { androidx.compose.ui.graphics.Path() }
    Box(
        Modifier.weight(1f).height(BAR_ROW).drawBehind {
            val l = 1.dp.toPx(); val r = size.width - l; val m = size.width / 2f; val tip = minOf(9.dp.toPx(), m - l); val t = 4.dp.toPx(); val b = size.height - 5.dp.toPx(); val c = 4.dp.toPx()
            tag.rewind()
            tag.moveTo(l + c, t); tag.lineTo(r - c, t); tag.quadraticTo(r, t, r, t + c); tag.lineTo(r, b)
            tag.lineTo(m + tip, b); tag.lineTo(m, size.height + CARD_FOOT.toPx()); tag.lineTo(m - tip, b); tag.lineTo(l, b); tag.lineTo(l, t + c); tag.quadraticTo(l, t, l + c, t); tag.close()
            drawPath(tag, ink.copy(alpha = 0.22f))
        }.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.TopCenter,
    ) { Icon(com.subspace.stickerlab.ui.common.AppIcons.AddUnder, label, Modifier.padding(top = 6.5.dp).size(16.dp), tint = ink) }
}

/** How high the row of buttons under an effect's title is (what is touched; the buttons look 8 dp lower). */
private val BAR_ROW = 30.dp

/** What is between an effect card's button row and its bottom edge: the title row's padding and the card's own, 2 dp each. */
private val CARD_FOOT = 4.dp

/** An effect card's corners, and the room over and under it. */
internal val CARD_SHAPE = RoundedCornerShape(12.dp)
internal val CARD_GAP = 3.dp

@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun EffectCard(
    m: Effect,
    index: Int,
    count: Int,
    elId: String,
    particles: Boolean,
    ui: EditorUi,
    vm: EditorViewModel,
    onColor: ColorOpener,
    onPlace: (Placing) -> Unit,
    onMenu: () -> Unit,
    onTiming: () -> Unit = {},
    /** The drag handle's gesture (drag the card to another place in the list). */
    dragHandle: Modifier = Modifier,
    /** Set on a Background's first drawn effect: its chip shows and sets the element's blend over the scene. */
    sceneBlend: com.subspace.stickerlab.data.ElementBlend? = null,
    /** The + on the card: opens the add menu; the new effect goes right under this one. */
    onAddBelow: () -> Unit = {},
    /** Opens the small variant of its property panel ([EffectPropertyPopup]); [onMenu] opens the panel itself. */
    onPopup: (androidx.compose.ui.geometry.Rect?) -> Unit = {},
    /** Several elements are selected: what the card stands for. */
    shared: SharedCard? = null,
) {
    // per element and effect, so it stays put when switching tabs / elements or moving effects
    com.subspace.stickerlab.ui.common.Folds.Init()
    val foldKey = "fx/$elId/${m.id}"
    val open = com.subspace.stickerlab.ui.common.Folds.isOpen(foldKey, default = false)
    val toggle = { com.subspace.stickerlab.ui.common.Folds.set(foldKey, !open) }
    // every box an effect can have (open / closed per effect type): holding a box's title or the
    // effect's title folds / unfolds all of them
    val boxKey = { s: String -> "fxbox/${m.type.name}/$s" }
    val boxKeys = remember(m.type) { listOf("text", "look", "gradient", "curves", "colors", "place", "motion", "mix").map(boxKey) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    // closed: opened with all its boxes; open: all boxes folded, or all unfolded when all are folded
    val toggleAll = {
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        val anyOpen = boxKeys.any { com.subspace.stickerlab.ui.common.Folds.isOpen(it) }
        if (!open) { com.subspace.stickerlab.ui.common.Folds.set(foldKey, true); com.subspace.stickerlab.ui.common.setFolds(boxKeys, true) }
        else com.subspace.stickerlab.ui.common.setFolds(boxKeys, !anyOpen)
    }
    val spec = m.spec
    val set: (Effect, Boolean) -> Unit = { nm, live -> { d: com.subspace.stickerlab.data.AnimDoc -> d.updateElement(elId) { it.updateMod(m.id) { nm } } }.let { if (live) vm.update(it) else vm.edit(it) } }
    val linked = Links.into(ui.doc, Props.mod(elId, m.id)) != null
    val shape = CARD_SHAPE
    // what the bar shows (chosen in the effects' menus)
    val bar = vm.appPrefs.settings.collectAsState().value
    // the blend mode, on the bar or (hidden there) in the Mixing settings: tap for the menu of them (open / closed; ◀ ▶ in it step through them)
    val blendPick: @Composable () -> Unit = {
        var blendMenu by remember { mutableStateOf(false) }
        val bs = if (sceneBlend != null) null else ModBlend.choices(m.type)
        val sbs = com.subspace.stickerlab.data.ElementBlend.entries
        val pickScene = { b: com.subspace.stickerlab.data.ElementBlend -> vm.editSel { withSceneBlend(it, m.id, b) } }
        Box {
            com.subspace.stickerlab.ui.common.BlendButton(
                label = if (sceneBlend != null) "Scene: " + sceneBlend.label else m.blend.label,
                color = if (sceneBlend != null) SCENE_BLEND_ORANGE else MaterialTheme.colorScheme.primary,
                clickLabel = if (sceneBlend != null) "Blend modes of the Panel over the scene" else "Blend modes",
            ) { blendMenu = !blendMenu }
            if (sceneBlend != null) {
                val pv = if (blendMenu) blendPreviewUi(true, BlendTarget.Scene(elId, m.id)) else null
                com.subspace.stickerlab.ui.common.BlendMenu(
                    blendMenu, { blendMenu = false }, sbs.map { it.label }, sbs.indexOf(sceneBlend), "Blend over the scene",
                    previews = pv?.previews, showPreviews = pv?.show == true, onShowPreviews = pv?.setShow,
                ) { i -> pickScene(sbs[i]) }
            }
            else {
                val pv = if (blendMenu) blendPreviewUi(true, BlendTarget.Fx(elId, m.id, bs!!)) else null
                com.subspace.stickerlab.ui.common.BlendMenu(
                    blendMenu, { blendMenu = false }, bs!!.map { it.label }, bs.indexOf(m.blend), "Blend",
                    previews = pv?.previews, showPreviews = pv?.show == true, onShowPreviews = pv?.setShow,
                ) { i -> set(m.copy(blend = bs[i]), false) }
            }
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(vertical = CARD_GAP).clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (m.on) 0.55f else 0.25f))
            .border(1.dp, if (linked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        // the title, blend mode, opacity and switch in one row, the effect's buttons in a row under it
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            // the grip, and under it the arrow that opens the settings
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // (on several elements: on how many, green when on all)
                if (shared != null) SharedCount(shared) else Icon(
                    Icons.Filled.DragIndicator, "Drag to reorder",
                    dragHandle.size(width = 26.dp, height = 28.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
                Box(
                    Modifier.size(width = 26.dp, height = 28.dp).clip(RoundedCornerShape(6.dp))
                        .combinedClickable(onLongClickLabel = "Fold / unfold all settings", onLongClick = toggleAll) { toggle() },
                    contentAlignment = Alignment.Center,
                ) { Icon(if (open) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowRight, if (open) "Close the settings" else "Open the settings", Modifier.size(20.dp)) }
            }
            // the effect with its settings as they are, playing
            if (bar.shows(com.subspace.stickerlab.data.FxBarItem.FRAMES)) FxHeaderPreview(ui.doc, elId, m.id, m.title, bar, vm, Modifier.padding(start = 2.dp, end = 3.dp))
            Column(Modifier.weight(1f).padding(start = 2.dp)) {
                // the name, how it is mixed in (blend mode, opacity) and the on / off switch
                Row(Modifier.fillMaxWidth().height(26.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (shared != null) m.title + shared.which else "${count - index}. ${m.title}") + if (linked) " ⛓" else "",
                    Modifier.weight(0.4f).padding(start = 2.dp, end = 4.dp), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (m.on) null else TextDecoration.LineThrough,
                    color = if (linked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                )
                // its colors as stripes: a tap opens the picker on the first (with bubbles for the others)
                val colors = if (bar.shows(com.subspace.stickerlab.data.FxBarItem.COLOR)) spec.colors.filter { !it.hidden && com.subspace.stickerlab.data.GroupFx.shows(m, it) } else emptyList()
                if (colors.isNotEmpty()) Box(
                    Modifier.padding(end = 5.dp).height(26.dp).clip(RoundedCornerShape(9.dp))
                        .clickable(onClickLabel = "Change the colors") { onColor("${m.title}: ${colors[0].label}", Props.modColor(elId, m.id, colors[0].key), PATTERN_COLORS) },
                    contentAlignment = Alignment.Center,
                ) {
                    val pill = RoundedCornerShape(9.dp)
                    Row(Modifier.size(width = 36.dp, height = 18.dp).clip(pill).background(CheckerBrush).border(1.dp, MaterialTheme.colorScheme.outline, pill)) {
                        colors.forEach { cs -> Box(Modifier.weight(1f).fillMaxHeight().background(Color(m.c(cs.key)))) }
                    }
                }
                if (bar.shows(com.subspace.stickerlab.data.FxBarItem.BLEND)) Box(Modifier.weight(0.28f), contentAlignment = Alignment.CenterStart) { blendPick() }
                if (bar.shows(com.subspace.stickerlab.data.FxBarItem.OPACITY)) com.subspace.stickerlab.ui.common.MiniSlider(
                    "Opacity", m.opacity, 0f..1f, 1f, { v -> set(m.copy(opacity = v), true) }, vm::commit,
                    null, { v -> "${Math.round(v * 100f)}%" }, Props.modParam(elId, m.id, "@opacity"), Modifier.weight(0.32f).padding(start = 5.dp).height(26.dp),
                    track = com.subspace.stickerlab.ui.common.Tracks.Overlay,
                )
                // (takes only the room it looks like)
                if (bar.shows(com.subspace.stickerlab.data.FxBarItem.SWITCH)) Switch(m.on, { set(m.copy(on = it), false) }, Modifier.size(width = 36.dp, height = 26.dp).wrapContentSize(unbounded = true).scale(0.65f).height(32.dp))
                }
                if (shared != null) Row(Modifier.fillMaxWidth().padding(top = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                    shared.onFilter?.let { BarButton(Icons.Filled.FilterAlt, "Show this effect on each element", tint = MaterialTheme.colorScheme.primary, onClick = it) }
                    BarButton(Icons.Filled.ContentCopy, "Copy the effect", tint = ACT_COPY) { vm.copy(Props.mod(elId, m.id)) }
                    if (m.type == EffectType.NODE_FX) LocalNodeEditor.current?.let { openNodes -> BarButton(Icons.Filled.AccountTree, "Edit nodes", tint = CODE_ORANGE) { openNodes(elId, m.id) } }
                    BarButton(Icons.Filled.Delete, "Delete the effect" + if (shared.count > 1) " from ${shared.count} elements" else "", tint = DANGER, onClick = shared.onDelete)
                    val at = remember { ButtonPlace() }
                    BarButton(Icons.Filled.MoreHoriz, "More (hold: the whole panel)", at.mark, onLongClick = onMenu) { onPopup(at.now()) }
                } else Row(Modifier.fillMaxWidth().padding(top = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                    // the new one goes under this one: folded, right into the gap the + points at; open, the gap is far down
                    val addBelow = { vm.insertBelow = m.id; onAddBelow() }
                    if (!bar.shows(com.subspace.stickerlab.data.FxBarItem.ADD)) Unit
                    else if (open) BarButton(com.subspace.stickerlab.ui.common.AppIcons.AddUnder, "Add an effect under this one", onClick = addBelow)
                    else GapAddButton("Add an effect under this one", addBelow)
                    // the effect clipboard (the ⋯ menu has all of its entries): copy, the last one pasted, a live link to it
                    val copied = vm.clipboard.slots.collectAsState().value[com.subspace.stickerlab.data.ClipKind.EFFECT]?.firstOrNull()
                    val fxPath = Props.mod(elId, m.id)
                    if (bar.shows(com.subspace.stickerlab.data.FxBarItem.COPY)) BarButton(Icons.Filled.ContentCopy, "Copy the effect", tint = ACT_COPY) { vm.copy(fxPath) }
                    if (bar.shows(com.subspace.stickerlab.data.FxBarItem.PASTE)) BarButton(
                        Icons.Filled.ContentPaste, "Paste under this one (hold: over this one)", enabled = copied != null, tint = ACT_COPY,
                        onLongClick = { if (copied?.mods?.size == 1) vm.paste(copied, fxPath) },
                    ) { copied?.let { vm.pasteEffectsUnder(it, elId, m.id) } }
                    val into = Links.into(ui.doc, fxPath)
                    // (only to a copy of the same kind of effect)
                    val canLink = copied != null && copied.mods?.singleOrNull()?.type == m.type && copied.sourcePath.isNotEmpty() && Links.compatible(copied.sourcePath, fxPath) && Props.exists(ui.doc, copied.sourcePath)
                    // (a link of all the element's effects is undone in the menu)
                    if (!bar.shows(com.subspace.stickerlab.data.FxBarItem.LINK)) Unit
                    else if (into != null) BarButton(Icons.Filled.LinkOff, "Unlink", tint = ACT_LINK) { if (into.target == fxPath) vm.removeLink(into.id) else onMenu() }
                    else BarButton(Icons.Filled.Link, "Link to the copied effect (live)", enabled = canLink, tint = ACT_LINK) { copied?.let { vm.linkFrom(it, fxPath) } }
                    // up the list = later in the stack (on top), like Layers
                    // held: all the way to the top / bottom of the list
                    if (bar.shows(com.subspace.stickerlab.data.FxBarItem.ARROWS)) {
                        BarButton(
                            Icons.Filled.ArrowUpward, "Up (applied later; hold: to the top)", enabled = index > 0,
                            onLongClick = { vm.moveEffectToEnd(m.id, up = false) },
                        ) { vm.moveMod(m.id, up = false) }
                        BarButton(
                            Icons.Filled.ArrowDownward, "Down (applied earlier; hold: to the bottom)", enabled = index < count - 1,
                            onLongClick = { vm.moveEffectToEnd(m.id, up = true) },
                        ) { vm.moveMod(m.id, up = true) }
                    }
                    // on the screen instead of in the scene (lit: on), as in its Mixing settings
                    if (bar.shows(com.subspace.stickerlab.data.FxBarItem.CAMERA_STATIC)) {
                        val still = isCameraStatic(m, ui.doc.element(elId))
                        BarButton(
                            Icons.Filled.Videocam, if (still) "Camera static: on (the camera does not move it)" else "Camera static: off (moves with the scene)",
                            tint = if (still) MaterialTheme.colorScheme.primary else Color.Unspecified,
                        ) { set(withCameraStatic(m, ui.doc.element(elId), !still), false) }
                    }
                    // a Node effect: its editor, also while the card is folded
                    if (m.type == EffectType.NODE_FX && bar.shows(com.subspace.stickerlab.data.FxBarItem.NODES)) LocalNodeEditor.current?.let { openNodes -> BarButton(Icons.Filled.AccountTree, "Edit nodes", tint = CODE_ORANGE) { openNodes(elId, m.id) } }
                    // a tap: the small window; held: the whole property panel
                    val at = remember { ButtonPlace() }
                    BarButton(Icons.Filled.MoreHoriz, "Variant / copy / paste / link / delete (hold: the whole panel)", at.mark, onLongClick = onMenu) { onPopup(at.now()) }
                }
            }
        }
        Column {
        if (!open) return@Column
        androidx.compose.runtime.CompositionLocalProvider(com.subspace.stickerlab.ui.common.LocalFoldGroup provides boxKeys) {
        val hideDescription = vm.appPrefs.settings.collectAsState().value.hideFxDescriptions
        if (spec.description.isNotEmpty() && !hideDescription) Hint(spec.description)
        if (m.type in com.subspace.stickerlab.anim.DepthFx.TYPES && !hideDescription) Hint(
            if (elId == com.subspace.stickerlab.data.AnimDoc.CAMERA_ID) "Goes by how far away each layer is (Layers › Depth): their spacing and own depths; the field of view can stay off."
            else "On an element it works as if the element were round. For the whole scene and its layers, add it to the camera.",
        )
        // the settings in boxes by what they change (open / closed remembered per effect type)
        val shownParams = spec.params.filter { p -> m.type != EffectType.GRAB_PASS && m.type != EffectType.MASK && p.visible?.invoke { k -> m.p(k) } != false }
        // a border's "Cut off outside": with the mixing options (how it is combined with the frame)
        val cutParam = if (com.subspace.stickerlab.data.BorderSets.isBorder(m.type)) shownParams.firstOrNull { it.key == "cut" } else null
        val bySection = fxSections(shownParams.filter { it !== cutParam })
        // (a gradient's are in its Gradient Editor)
        val colorRows = if (com.subspace.stickerlab.data.Gradients.has(m.type)) emptyList() else spec.colors.filter { !it.hidden && com.subspace.stickerlab.data.GroupFx.shows(m, it) }
        val timing = spec.timed && m.i("speed") != 0
        val look = bySection[FxSection.LOOK].orEmpty()
        val colorParams = bySection[FxSection.COLOR].orEmpty()
        val place = bySection[FxSection.PLACE].orEmpty()
        val motion = bySection[FxSection.MOTION].orEmpty()
        val hasColors = colorParams.isNotEmpty() || colorRows.isNotEmpty()
        // settings as bubbles: more and smaller groups, a choice as the button of one
        val bubbles = com.subspace.stickerlab.ui.common.SliderLook.bubbles
        val hasPlace = place.isNotEmpty() || spec.anchorLabel != null
        val hasMotion = motion.isNotEmpty() || timing
        @Composable
        fun params(list: List<com.subspace.stickerlab.data.ParamSpec>) = (if (!bubbles) list else bubbleOrder(list)).forEach { p -> androidx.compose.runtime.key(p.key) {
            // (its own place each: an open menu stays while what it sets shows or hides others)
            val path = Props.modParam(elId, m.id, p.key)
            val onChange = { v: Float -> set(m.copy(params = m.params + (p.key to v)), true) }
            if (LinkModes.has(m, p.key)) ModeRow(p, m.p(p.key), path, { onChange(it); vm.commit() }, if (!LinkModes.picks(m, p.key)) null else ({ LinkedElementPick(m, elId, ui.doc) { set(it, false) } }))
            else if (com.subspace.stickerlab.anim.PalettePreviews.has(m.type, p.key)) ParamControl(p, m.p(p.key), onChange, vm::commit, path, effect = m.type)
            else if (ModePictures.shows(m.type, spec.group, p)) ModeTiles(p, m, vm, path, onChange, vm::commit)
            else if (bubbles && ModePictures.pops(m.type, spec.group, p)) ModePop(p, m, vm, path) { onChange(it); vm.commit() }
            // (a gradient's choices in its own colors)
            else if (m.type == EffectType.GRADIENT) androidx.compose.runtime.CompositionLocalProvider(LocalChoicePictures provides gradientPictures(m)) { ParamControl(p, m.p(p.key), onChange, vm::commit, path) }
            else ParamControl(p, m.p(p.key), onChange, vm::commit, path, effect = m.type)
        } }
        val textPart = if (spec.text == null) null else SettingPart(boxKey("text"), "Text", bars = true) {
            val host = LocalPropHost.current
            val textPath = Props.modText(elId, m.id)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    m.text, { set(m.copy(text = it), true) }, label = { Text("Text (new line = ↵)") },
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f).typeAboveKeyboard("Text of the effect", m.text, { set(m.copy(text = it), true) }, singleLine = false, onDone = vm::commit),
                )
                if (host != null) MiniButton(Icons.Filled.MoreVert, "Copy / paste / link the text") { host.open(textPath) }
            }
        }
        var fills by remember { mutableStateOf(false) }
        val shadowParts = if (!bubbles || m.type != EffectType.SHADOW) null else {
            fun num(key: String, v: Float) { set(m.copy(params = m.params + (key to v)), true); vm.commit() }
            val several = look.filter { it.key in SHADOW_SEVERAL }
            val style = look.firstOrNull { it.key == "style" }; val fill = look.firstOrNull { it.key == "fill" }
            listOf(
                SettingPart(boxKey("look"), "Shadow", tint = GROUP_PLAIN, end = style?.let { { GroundEnd(m.p("style") > 0.5f) { on -> num("style", if (on) 1f else 0f) } } }) {
                    params(look.filter { it !== style && it !== fill && it !in several })
                },
                SettingPart(boxKey("several"), "Several", tint = GROUP_PLAIN, end = fill?.let { { ChoiceEnd(it, m.p("fill"), fills) { fills = !fills } } }) {
                    if (fills && fill != null) androidx.compose.runtime.CompositionLocalProvider(com.subspace.stickerlab.ui.common.LocalBubbles provides false) { ParamControl(fill, m.p("fill"), { num("fill", it); fills = false }, vm::commit, Props.modParam(elId, m.id, "fill")) } else params(several)
                },
            )
        }
        val lookPart = if (look.isEmpty() || shadowParts != null) null else SettingPart(boxKey("look"), if (hasColors || hasPlace || hasMotion) "Look" else "Settings", look.size) {
            params(look)
            if (m.type == EffectType.BACKGROUND) CutShapeRow(m, { set(it, true) }, vm::commit)
        }
        val gradientPart = if (!com.subspace.stickerlab.data.Gradients.has(m.type)) null else SettingPart(boxKey("gradient"), "Gradient", bars = true) {
            GradientVariableRow(m, elId, vm)
            GradientEditor(m, elId, { nm, live -> set(nm, live) }, vm::commit, onColor)
        }
        val curvesPart = if (m.type != EffectType.CURVES) null else SettingPart(boxKey("curves"), "Curves", bars = true) {
            CurvesEditor(m, { nm, live -> set(nm, live) }, vm::commit)
        }
        val grabPart = if (m.type != EffectType.GRAB_PASS) null else SettingPart(boxKey("grab"), "Grab write", bars = true) {
            GrabSettings(m, elId, ui.doc, vm) { nm, live -> set(nm, live) }
        }
        // (one picked beside its mode is not asked for again)
        val linkPart = com.subspace.stickerlab.data.ExtraSpecs.link(m)?.takeIf { shownParams.none { p -> LinkModes.picks(m, p.key) } }?.let { label ->
            SettingPart(boxKey("link"), "Other element", short = "Element", bars = true) { LinkedElementRow(label, m, elId, ui.doc) { set(it, false) } }
        }
        val nodesPart = if (m.type != EffectType.NODE_FX) null else SettingPart(boxKey("nodes"), "Nodes", bars = true) {
            NodeMenu(m, elId, ui.doc, { nm, live -> set(nm, live) }, vm::commit, onColor)
        }
        val gradEnd = bubbles && hasColors && SharedFx.gradientFor(m.spec)
        var grads by remember { mutableStateOf(false) }
        val colorsPart = if (!hasColors) null else SettingPart(
            boxKey("colors"), "Colors", colorParams.size + colorRows.size, tint = GROUP_LOOKS, end = if (gradEnd) ({ GradientEnd(m, grads) { grads = !grads } }) else null,
        ) {
            if (gradEnd && grads) { GradientPicks(m) { k -> grads = false; set(m.copy(params = m.params + (SharedFx.GRAD to k.toFloat())), true); vm.commit() }; return@SettingPart }
            params(colorParams)
            colorRows.forEach { cs ->
                val path = Props.modColor(elId, m.id, cs.key)
                HueRow(
                    cs.label, m.c(cs.key), { v -> set(m.copy(colors = m.colors + (cs.key to v)), true) }, vm::commit,
                    onCustom = { onColor("${m.title}: ${cs.label}", path, PATTERN_COLORS) }, propPath = path,
                )
            }
        }
        val anchorRow: @Composable () -> Unit = {
            if (spec.anchorLabel != null) {
                val path = Props.modAnchor(elId, m.id)
                AnchorRow(
                    spec.anchorLabel!!.take(8), m.anchor, if (ui.doc.element(elId)?.pivot?.on == true) "element anchor" else "element center", ui.doc.anchors, path,
                    onChange = { r -> set(m.copy(anchor = r), false) },
                    onPlace = { onPlace(Placing(Placing.Kind.EFFECT_ANCHOR, path, "${m.title}: ${spec.anchorLabel}")) },
                    onNewAnchor = {
                        val id = vm.addAnchor("${m.title} ${spec.anchorLabel}", scene = false)
                        vm.edit { d -> Props.setAnchorRef(d, path, m.anchor.copy(mode = AnchorMode.NAMED, anchorId = id)) }
                    },
                )
            }
        }
        val placePart = if (!hasPlace || bubbles && place.isEmpty()) null else SettingPart(
            boxKey("place"), "Placement", place.size + if (spec.anchorLabel != null) 1 else 0, short = "Place", tint = GROUP_PLACE,
        ) { params(place); if (!bubbles) anchorRow() }
        val anchorPart = if (!bubbles || spec.anchorLabel == null) null else SettingPart(boxKey("anchor"), spec.anchorLabel!!, short = spec.anchorLabel!!.substringBefore(' ').take(8), tint = GROUP_PLACE) { anchorRow() }
        val variation = bySection[FxSection.VARIATION].orEmpty()
        val variationPart = if (variation.isEmpty()) null else SettingPart(boxKey("variation"), "Variation", variation.size) { params(variation) }
        val motionPart = if (!hasMotion) null else SettingPart(boxKey("motion"), "Motion", motion.size + if (timing) 2 else 0, tint = GROUP_MOTION) {
            params(motion)
            // animated effects: how the timing of each cycle runs
            if (timing) {
                if (!bubbles) TimingRow(m.timing, onTiming)
                TimeOffsetRow(m.offset, { v -> set(m.copy(offset = v), true) }, vm::commit, Props.modParam(elId, m.id, "@offset"), clipOf(m))
                if (bubbles) TimingRow(m.timing, onTiming)
            }
        }
        // what every effect has: where and when it applies, a gradient in place of its colors
        fun shared(gradient: Boolean) = sharedRows(m, gradient, { set(it, true) }, vm::commit, { Props.modParam(elId, m.id, it) }) { cs ->
            val path = Props.modColor(elId, m.id, cs.key)
            HueRow(cs.label, m.c(cs.key), { v -> set(m.copy(colors = m.colors + (cs.key to v)), true) }, vm::commit, onCustom = { onColor("${m.title}: ${cs.label}", path, PATTERN_COLORS) }, propPath = path)
        }
        val gradRows = shared(true).filterNot { gradEnd && it.key == SharedFx.GRAD }; val whereRows = shared(false)
        val ownGradientPart = if (gradRows.isEmpty()) null else SettingPart(boxKey("owngradient"), "Gradient colors", gradRows.size, short = "Gradient", tint = GROUP_LOOKS) { gradRows.forEach { it.body() } }
        val whenAt = whereRows.indexOfFirst { it.key == SharedFx.BEAT }
        val whereParts = if (!bubbles || whenAt < 0) null else listOf(
            SettingPart(boxKey("where"), "Where", tint = GROUP_PLACE) { whereRows.take(whenAt).forEach { it.body() } },
            SettingPart(boxKey("when"), "When", tint = GROUP_MOTION) { whereRows.drop(whenAt).forEach { it.body() } },
        ).filterIndexed { i, _ -> i > 0 || whenAt > 0 }
        val wherePart = if (whereRows.isEmpty()) null else SettingPart(boxKey("where"), "Where and when", whereRows.size) { whereRows.forEach { it.body() } }
        // how it is combined with the picture
        // (the blend mode, the opacity and the switch: on the effect's bar; here when hidden there)
        val mixPart = SettingPart(boxKey("mix"), "Mixing", (if (particles) 2 else 1) + (if (cutParam != null) 1 else 0), bare = true) {
            cutParam?.let { params(listOf(it)) }
            if (!bar.shows(com.subspace.stickerlab.data.FxBarItem.SWITCH)) CompactToggle("Effect on", m.on) { v -> set(m.copy(on = v), false) }
            if (!bar.shows(com.subspace.stickerlab.data.FxBarItem.BLEND)) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Blend", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, end = 8.dp))
                blendPick()
            }
            if (!bar.shows(com.subspace.stickerlab.data.FxBarItem.OPACITY)) CompactSlider(
                "Opacity", m.opacity, 0f..1f, 1f, { v -> set(m.copy(opacity = v), true) }, vm::commit,
                track = com.subspace.stickerlab.ui.common.Tracks.Overlay, propPath = Props.modParam(elId, m.id, "@opacity"),
            )
            var mixInfo by remember { mutableStateOf(false) }
            val repeats = com.subspace.stickerlab.anim.SceneReach.hasElements(m.type) && !isCameraStatic(m, ui.doc.element(elId))
            // (the camera's own effects, those on the screen and what is no picture never write there)
            val deep = ui.doc.element(elId).let { el -> el != null && el.kind != ElementKind.CAMERA && !isCameraStatic(m, el) && m.type != com.subspace.stickerlab.data.EffectType.BEND }
            if (bubbles) ui.doc.element(elId).let { el ->
                MixToggles(
                    com.subspace.stickerlab.data.EffectMask.on(m), isCameraStatic(m, el), m.repeat.takeIf { repeats }, m.writesDepth.takeIf { deep },
                    { v -> set(com.subspace.stickerlab.data.EffectMask.with(m, v), false) }, { v -> set(withCameraStatic(m, el, v), false) }, { v -> set(m.copy(repeat = v), false) }, { v -> set(m.copy(writesDepth = v), false) }, { mixInfo = true },
                )
            } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.weight(1f)) { CompactToggle("Mask", com.subspace.stickerlab.data.EffectMask.on(m)) { v -> set(com.subspace.stickerlab.data.EffectMask.with(m, v), false) } }
                Box(Modifier.weight(1f)) {
                    val el = ui.doc.element(elId)
                    CompactToggle("Camera static", isCameraStatic(m, el)) { v -> set(withCameraStatic(m, el, v), false) }
                }
                MiniButton(Icons.AutoMirrored.Filled.HelpOutline, "What do these mean?") { mixInfo = true }
            }
            if (!bubbles && repeats) {
                CompactToggle("Repeat elements", m.repeat) { v -> set(m.copy(repeat = v), false) }
            }
            if (!bubbles && deep) CompactToggle("Writes depth", m.writesDepth) { v -> set(m.copy(writesDepth = v), false) }
            ui.doc.element(elId)?.let { owner -> RenderAnchorRow(owner, ui.doc, m) { st -> set(m.copy(renderStep = st), false) } }
            if (mixInfo) androidx.compose.material3.AlertDialog(
                onDismissRequest = { mixInfo = false },
                title = { Text("Mixing options") },
                text = {
                    Text(
                        "Mask: the effect shows only where the mask is. At first that is the element's own shape, so it does not spill past its edges. The Mask tab has more: the brightness of the picture so far, the effect before it, another layer…\n\n" +
                            "Camera static: the effect sits on the screen. The camera does not move, zoom or cut it.\n\n" +
                            "Repeat elements: when the camera sees past the frame, the effect's things (stars, rocks, balloons) repeat there too.\n\n" +
                            "Writes depth: what the effect draws counts for effects that go by depth (focus blur, fog, Depth nodes). Off, they see the element as if this effect were not there: good for glows, smoke and light.",
                    )
                },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { mixInfo = false }) { Text("OK") } },
            )
            if (particles) {
                Text("Works on", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
                com.subspace.stickerlab.ui.common.ChoiceBar(EffectSpace.entries.toList(), { it == m.space }, { it.label }) { sp -> set(m.copy(space = sp), false) }
            }
        }
        val ownMask = com.subspace.stickerlab.data.EffectMask.on(m) && com.subspace.stickerlab.data.EffectMask.offered(m)
        // the Mask effect: the same tab, with what it cuts
        val isMask = m.type == EffectType.MASK
        val maskBar: @Composable () -> Unit = { MaskBar(m, elId, vm.maskShown(ui) == elId to m.id, { vm.showMask(elId, m.id) }) { set(it, false) } }
        val ownMaskParts = if (!ownMask && !isMask) emptyList() else if (bubbles) listOfNotNull(
            SettingPart(boxKey("maskbar"), "Copy, paste, presets", bare = true) { maskBar() },
            if (!isMask) null else SettingPart(boxKey("maskcuts"), "What it cuts", short = "Cuts", tint = GROUP_PLACE) { MaskCutsTiles(m, elId, ui.doc, vm) { nm, live -> set(nm, live) } },
            SettingPart(boxKey("maskfrom"), "Mask from", short = "From", tint = GROUP_PLAIN) { MaskFromTiles(m, elId, ui.doc, vm::commit) { nm, live -> set(nm, live) } },
            SettingPart(boxKey("maskcut"), "Cut", tint = GROUP_LOOKS) { MaskCutBoxes(m, elId, vm) { nm, live -> set(nm, live) } },
        ) else listOf(SettingPart(boxKey("ownmask"), "Mask", bars = true) {
            maskBar()
            if (isMask) MaskSettings(m, elId, ui.doc, vm) { nm, live -> set(nm, live) } else EffectMaskSettings(m, elId, ui.doc, vm) { nm, live -> set(nm, live) }
        })
        // as boxes: its square buttons stand beside the colors; without colors they need no tab of their own
        val mixInLook = bubbles && !isMask && colorsPart == null && ownGradientPart == null
        // the boxes in bundles behind category buttons on top of them (or all as foldouts: app setting)
        val maskBundle = SettingBundle("Mask", Icons.Filled.ContentCut, ownMaskParts)
        EffectBoxes(m) { SettingBundles(
            "fxtab/${m.type.name}",
            // (the Mask effect's first)
            (if (isMask) listOf(maskBundle) else emptyList()) + listOf(
                SettingBundle("Look", Icons.Filled.Tune, listOfNotNull(grabPart, nodesPart, textPart, gradientPart, lookPart) + shadowParts.orEmpty() + listOfNotNull(linkPart, curvesPart, mixPart.takeIf { mixInLook })),
                SettingBundle("Mix · Color", Icons.Filled.Palette, if (bubbles) listOfNotNull(colorsPart, ownGradientPart, mixPart.takeIf { !mixInLook }) else listOfNotNull(mixPart, colorsPart, ownGradientPart)),
                SettingBundle("Motion · Place", Icons.Filled.OpenWith, if (bubbles) listOfNotNull(placePart, motionPart, anchorPart) + (whereParts ?: listOfNotNull(wherePart)) else listOfNotNull(motionPart, placePart, wherePart)),
                if (isMask) SettingBundle("Mask", Icons.Filled.ContentCut, emptyList()) else maskBundle,
                SettingBundle("Variation", Icons.Filled.Style, listOfNotNull(variationPart)),
            ),
        ) }
        if (m.type == com.subspace.stickerlab.data.EffectType.BEND) {
            val boneSystem = ui.doc.element(elId)?.boneSystem
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EditorButton("Edit bones", Icons.Filled.Edit) { vm.openBoneEditor(elId) }
                Text(
                    if (boneSystem == null || boneSystem.joints.isEmpty()) "No joints yet" else "${boneSystem.joints.size} joints · ${boneSystem.bones.size} bones",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (boneSystem != null && boneSystem.bones.isNotEmpty() && ui.doc.element(elId)?.motion?.anyOn != true) {
                Hint("Floppiness reacts to motion: give the element (or its parent) some motion to see it jiggle.")
            }
        }
        }
        Spacer(Modifier.height(4.dp))
        }
    }
}

/** Effect [m] of [el] sits on the screen: the camera does not move it. */
internal fun isCameraStatic(m: Effect, el: com.subspace.stickerlab.data.Element?): Boolean =
    if (el != null) com.subspace.stickerlab.anim.ScreenDefault.on(m, el) else com.subspace.stickerlab.anim.ScreenDefault.on(m, ElementKind.IMAGE)

/** [m] with that set to [on] (nothing stored where it is so by default). */
internal fun withCameraStatic(m: Effect, el: com.subspace.stickerlab.data.Element?, on: Boolean): Effect {
    val def = if (el != null) com.subspace.stickerlab.anim.ScreenDefault.byDefault(m, el) else com.subspace.stickerlab.anim.ScreenDefault.byDefault(m, ElementKind.IMAGE)
    return m.copy(screen = if (on == def) null else on)
}

/** The boxes an effect's settings are sorted into (see [fxSection]). */
internal enum class FxSection { LOOK, COLOR, PLACE, MOTION, VARIATION }

/** A Drop shadow's settings about more than one of it, a group of their own as bubbles. */
private val SHADOW_SEVERAL = setOf("stack", "soften", "jump")

private val COLOR_KEYS = setOf(
    "tint", "hue", "hueVar", "saturation", "brightness", "contrast", "rainbow", "temperature", "vibrance", "gamma",
    "exposure", "sepia", "mono", "palette", "colorMode", "twoColor", "holo",
)
private val PLACE_KEYS = setOf(
    "angle", "dir", "direction", "rot", "turn", "place", "area", "side", "align", "axis", "margin", "corner", "distance",
    "spacing", "gap", "pan", "zoom", "mirror", "flip", "tile", "emitter", "emitW", "emitH", "gravityDir", "alignToMotion",
    "clipToFrame", "fromShape", "dutch", "ground",
)
private val MOTION_KEYS = setOf(
    "speed", "speedVar", "hold", "pause", "pingPong", "random", "timer", "anim", "cycles", "rate", "life", "bounce", "spin",
    "spinVar", "shake", "flicker", "float", "gravity", "wind", "drift", "fadeIn", "fadeOut", "out", "jello", "spring",
    "stiffness", "drag", "motion", "shutter", "leaveBehind", "bursts",
)
private val MOTION_WORDS = listOf("shake", "flicker", "swing", "bounce", "spin", "float", "drift", "delay", "/ loop", "per loop", "fade out", "fade in", "hold")
private val COLOR_WORDS = listOf("color", "colour", "hue", "tint", "saturation", "brightness")

/**
 * Which box a setting goes in, from its key (most effects share key names) and else its label;
 * everything not about colors, where / which way or timing is part of the look.
 */
/** The Grab write effect's settings: Set / Get, the name it stores or shows, and how. */
@Composable
private fun GrabSettings(m: Effect, elId: String, doc: com.subspace.stickerlab.data.AnimDoc, vm: EditorViewModel, set: (Effect, Boolean) -> Unit) {
    val gets = com.subspace.stickerlab.data.Grabs.gets(m)
    // (its own name, while it stores, is not one to pick)
    val names = remember(doc, m.id) { com.subspace.stickerlab.data.Grabs.sources(doc).filter { it.mod.id != m.id } }
    val missing = m.text.isBlank() || (gets && names.none { it.node.ref == m.text })
    var open by remember(m.id, gets) { mutableStateOf(false) }
    m.spec.params.forEach { p ->
        if (p.visible?.invoke { k -> m.p(k) } == false) return@forEach
        val path = Props.modParam(elId, m.id, p.key)
        if (p.key != com.subspace.stickerlab.data.Grabs.MODE) { ParamControl(p, m.p(p.key), { v -> set(m.copy(params = m.params + (p.key to v)), true) }, vm::commit, path, effect = m.type); return@forEach }
        // (its name, or which one is shown, to the right of the mode)
        ModeRow(p, m.p(p.key), path, { v -> set(com.subspace.stickerlab.data.Grabs.withMode(doc, m, v), true); vm.commit() }) {
            PickBox(when { !gets -> m.text.ifBlank { "Name it" }; m.text.isBlank() -> "Pick a grab"; else -> m.text + if (missing) " (missing)" else "" }, missing, if (gets) "Show" else "Name") { open = true }
            if (gets) androidx.compose.material3.DropdownMenu(open, { open = false }) {
                if (names.isEmpty()) Text("Nothing is stored yet: add a Grab write effect (Set) or a Grab write node", fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                names.distinctBy { it.node.ref }.forEach { s ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = {
                            Column {
                                Text(s.node.ref, fontSize = 13.sp)
                                Text(s.el.name.ifBlank { s.el.kind.label }, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        onClick = { set(m.copy(text = s.node.ref), false); open = false },
                    )
                }
            }
        }
    }
    if (open && !gets) RenameDialog(m.text, "Name of the grab write", "Get effects and Grab read nodes find it by this name") { nm ->
        open = false
        val to = nm?.trim().orEmpty()
        // its readers follow
        if (to.isNotEmpty() && to != m.text) { if (m.text.isBlank()) set(m.copy(text = to), false) else vm.edit { d -> com.subspace.stickerlab.data.Grabs.rename(d, m.text, to) } }
    }
}

/** [params] sorted into their boxes; the angle of a free direction goes where that direction is picked (right before it). */
internal fun fxSections(params: List<com.subspace.stickerlab.data.ParamSpec>): Map<FxSection, List<com.subspace.stickerlab.data.ParamSpec>> =
    params.withIndex().groupBy({ (i, p) -> (if (p.key == com.subspace.stickerlab.data.FreeDirection.ANGLE && i > 0) params[i - 1] else p).let { fxSection(it.key, it.label) } }) { it.value }

internal fun fxSection(key: String, label: String): FxSection {
    // (what all effects of its kind have: a part of its own)
    if (key.startsWith(com.subspace.stickerlab.data.GroupFx.MARK)) return FxSection.VARIATION
    // (held by a tape or a pin, not for how long)
    if (label.startsWith("Held")) return FxSection.LOOK
    when (key) {
        in COLOR_KEYS -> return FxSection.COLOR
        in PLACE_KEYS -> return FxSection.PLACE
        in MOTION_KEYS -> return FxSection.MOTION
    }
    val l = label.lowercase()
    return when {
        MOTION_WORDS.any { it in l } -> FxSection.MOTION
        COLOR_WORDS.any { it in l } -> FxSection.COLOR
        else -> FxSection.LOOK
    }
}

/**
 * Effects tab: the element's legacy basic color adjustments (before its effects). New work uses the color
 * effects instead, so this only shows for an element that still carries an adjustment, to edit or reset it.
 */
@Composable
fun ColorAdjustSection(ui: EditorUi, vm: EditorViewModel) {
    val el = ui.selected ?: return
    if (!el.kind.draws && el.kind != ElementKind.CAMERA) return
    if (el.adjust.isDefault) return
    Foldout("coloradjust", "Color" + if (el.adjust.isDefault) "" else " (adjusted)", Icons.Filled.Palette) {
        Props.adjustSpecs.forEach { spec ->
            val path = Props.adjust(el.id, spec.key)
            ParamControl(spec, Props.number(ui.doc, path) ?: spec.default, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Hint("Applied first, before all the effects (even the bottom one).")
            Spacer(Modifier.weight(1f))
            if (!el.adjust.isDefault) {
                androidx.compose.material3.TextButton(onClick = { vm.editSel { it.copy(adjust = com.subspace.stickerlab.data.ColorAdjust()) } }) { Text("Reset", fontSize = 12.sp) }
            }
        }
    }
}

/** The icon of an effect category (the jump strip of the add menu). */
fun catIcon(c: FxCat): androidx.compose.ui.graphics.vector.ImageVector = when (c) {
    FxCat.COLOR_SHIFT, FxCat.GRADIENTS, FxCat.GRADIENT_BGS -> Icons.Filled.Gradient
    FxCat.COLOR -> Icons.Filled.Palette
    FxCat.SPECIAL -> Icons.Filled.AccountTree
    FxCat.SCENE_SIM -> Icons.Filled.Water
    FxCat.SIMULATION, FxCat.SIM_FALLS, FxCat.SCENE_FALLS -> Icons.Filled.Water
    FxCat.FILTER -> Icons.Filled.FilterVintage
    FxCat.CAM_FILTER -> Icons.Filled.CameraAlt
    FxCat.RETRO -> Icons.Filled.Tv
    FxCat.STYLIZE -> Icons.Filled.Brush
    FxCat.STYLE_PRINT -> Icons.Filled.Print
    FxCat.STYLE_CRAFT -> Icons.Filled.Extension
    FxCat.OUTLINE_GLOW -> Icons.Filled.Flare
    FxCat.FIRE -> Icons.Filled.Whatshot
    FxCat.MATERIAL_NATURAL -> Icons.Filled.Park
    FxCat.WARP_SQUISH -> Icons.Filled.Compress
    FxCat.MOVED -> Icons.Filled.Compress
    FxCat.TRANSITION_BREAK -> Icons.Filled.Grain
    FxCat.OUTLINE -> Icons.Filled.BorderStyle
    FxCat.EDGE_LINES -> Icons.Filled.Polyline
    FxCat.MATERIAL -> Icons.Filled.Texture
    FxCat.LIGHT -> Icons.Filled.LightMode
    FxCat.SPOTLIGHTS -> Icons.Filled.Highlight
    FxCat.LASERS -> Icons.Filled.FlashOn
    FxCat.ELEMENTAL -> Icons.Filled.Bolt
    FxCat.BLUR -> Icons.Filled.BlurOn
    FxCat.SMEAR -> Icons.Filled.Air
    FxCat.CROWD -> Icons.Filled.Groups
    FxCat.GLITCH -> Icons.Filled.BrokenImage
    FxCat.WARP -> Icons.Filled.Waves
    FxCat.REPEAT -> Icons.Filled.AutoAwesomeMosaic
    FxCat.TRANSITION -> Icons.Filled.SwapHoriz
    FxCat.CAMERA -> Icons.Filled.PhotoCamera
    FxCat.DEPTH_FOCUS -> Icons.Filled.CenterFocusStrong
    FxCat.DEPTH_LIGHT -> Icons.Filled.LightMode
    FxCat.DEPTH_LOOK -> Icons.Filled.Palette
    FxCat.DEPTH_MOVE -> Icons.Filled.Waves
    FxCat.DECAL_FACE -> Icons.Filled.Face
    FxCat.DECAL_HEAD -> Icons.Filled.EmojiEvents
    FxCat.DECAL_WEAR -> Icons.Filled.Checkroom
    FxCat.DECAL_AROUND -> Icons.Filled.AutoAwesome
    FxCat.DECAL_BUBBLE -> Icons.Filled.ChatBubble
    FxCat.DECAL_BADGE -> Icons.Filled.Verified
    FxCat.DECAL_GAME -> Icons.Filled.SportsEsports
    FxCat.DECAL_DOODLE -> Icons.Filled.Gesture
    FxCat.DECAL_CRITTER -> Icons.Filled.Pets
    FxCat.DECAL_OBJECT -> Icons.Filled.Cake
    FxCat.DECAL_SYMBOL -> Icons.Filled.Tag
    FxCat.DECAL_SEASON -> Icons.Filled.AcUnit
    FxCat.MEME -> Icons.Filled.TagFaces
    FxCat.PATTERNS -> Icons.Filled.Wallpaper
    FxCat.PATTERN_MAKERS -> Icons.Filled.Favorite
    FxCat.WEATHER -> Icons.Filled.Cloud
    FxCat.PARTICLES -> Icons.Filled.Celebration
    FxCat.SCENE_CITY -> Icons.Filled.LocationCity
    FxCat.SCENE_LAND -> Icons.Filled.Landscape
    FxCat.SCENE_SPACE -> Icons.Filled.Public
    FxCat.SCENE_SMOKE -> Icons.Filled.LocalFireDepartment
    FxCat.SCENE_DEBRIS -> Icons.Filled.Category
    FxCat.SCREEN_LENS -> Icons.Filled.Videocam
    FxCat.SCREEN_FILM -> Icons.Filled.Movie
    FxCat.SCREEN_EYES -> Icons.Filled.Visibility
    FxCat.SCREEN_BEND -> Icons.Filled.PanoramaFishEye
    FxCat.SCREEN_LIGHT -> Icons.Filled.Celebration
    FxCat.SCREEN_LAMP -> Icons.Filled.Lightbulb
    FxCat.SCREEN_OUTSIDE -> Icons.Filled.WbSunny
    FxCat.SCREEN_FLASH -> Icons.Filled.FlashOn
    FxCat.SCREEN_FRAME -> Icons.Filled.CropFree
    FxCat.SCREEN_LOOK -> Icons.Filled.CenterFocusStrong
    FxCat.SCREEN_DEVICE -> Icons.Filled.Smartphone
    FxCat.SCREEN_TV -> Icons.Filled.Tv
    FxCat.BORDER_LINES -> Icons.Filled.BorderStyle
    FxCat.BORDER_WAVES -> Icons.Filled.Waves
    FxCat.BORDER_SHAPES -> Icons.Filled.Category
    FxCat.BORDER_EDGES -> Icons.Filled.ViewWeek
    FxCat.BORDER_CUTE -> Icons.Filled.Favorite
    FxCat.BORDER_NATURE -> Icons.Filled.LocalFireDepartment
    FxCat.BORDER_BANDS -> Icons.Filled.GridOn
    FxCat.BORDER_VIGNETTE -> Icons.Filled.Contrast
    FxCat.BORDER_GLOWS -> Icons.Filled.LightMode
    FxCat.BORDER_GRUNGE -> Icons.Filled.Texture
    FxCat.BORDER_PATTERNS -> Icons.Filled.AutoAwesomeMosaic
    FxCat.BORDER_FRAMES -> Icons.Filled.CropFree
    FxCat.BORDER_PLAYFUL -> Icons.Filled.EmojiEmotions
    FxCat.TEXT_IN_OUT -> Icons.AutoMirrored.Filled.Login
    FxCat.TEXT_MOTION -> Icons.Filled.TextRotationAngleup
    FxCat.TEXT_LOOK -> Icons.Filled.FormatColorText
    FxCat.TEXT_MOOD -> Icons.Filled.Mood
}

/** The icon of an add-effect menu page (its sub navbar). */
fun pageIcon(p: FxPage): ImageVector = when (p) {
    FxPage.FX_COLOR -> Icons.Filled.Palette
    FxPage.FX_STYLE -> Icons.Filled.Brush
    FxPage.FX_OUTLINE -> Icons.Filled.BorderStyle
    FxPage.FX_LIGHT -> Icons.Filled.LightMode
    FxPage.FX_DEFORM -> Icons.Filled.Waves
    FxPage.FX_GLITCH -> Icons.Filled.BrokenImage
    FxPage.FX_MOMENTS -> Icons.Filled.SwapHoriz
    FxPage.FX_DEPTH -> Icons.Filled.Layers
    FxPage.FX_FLUID, FxPage.BG_FLUID -> Icons.Filled.Water
    FxPage.FX_SPECIAL -> Icons.Filled.AccountTree
    FxPage.DC_WEAR -> Icons.Filled.Face
    FxPage.DC_AROUND -> Icons.Filled.AutoAwesome
    FxPage.DC_SIGNS -> Icons.Filled.ChatBubble
    FxPage.DC_DOODLE -> Icons.Filled.Gesture
    FxPage.BG_BASICS -> Icons.Filled.FormatColorFill
    FxPage.BG_STRIPES -> Icons.Filled.ViewWeek
    FxPage.BG_PATTERNS -> Icons.Filled.GridOn
    FxPage.BG_CIRCLES -> Icons.Filled.Cyclone
    FxPage.BG_NOISE -> Icons.Filled.Cloud
    FxPage.BG_CUTE -> Icons.Filled.Favorite
    FxPage.BG_THEMES -> Icons.Filled.Park
    FxPage.BG_OVERLAYS -> Icons.Filled.Celebration
    FxPage.SC_LENS -> Icons.Filled.Videocam
    FxPage.SC_LIGHTS -> Icons.Filled.LightMode
    FxPage.SC_VIEWS -> Icons.Filled.CropFree
    FxPage.SC_SCREENS -> Icons.Filled.Smartphone
    FxPage.SC_OVER -> Icons.Filled.Thunderstorm
    FxPage.BD_LINES -> Icons.Filled.BorderStyle
    FxPage.BD_SHAPES -> Icons.Filled.Category
    FxPage.BD_SHADES -> Icons.Filled.Contrast
    FxPage.BD_BANDS -> Icons.Filled.GridOn
    FxPage.TX_IN_OUT -> Icons.AutoMirrored.Filled.Login
    FxPage.TX_MOTION -> Icons.Filled.TextRotationAngleup
    FxPage.TX_LOOK -> Icons.Filled.FormatColorText
}

/** The page of the add-effect menu shown for [tab]: [picked] if it is one of that tab's, else its first. */
fun shownFxPage(tab: Int, picked: FxPage?): FxPage = picked?.takeIf { it.tab == tab } ?: FxPage.of(tab).first()

/**
 * The add-effect menu's sub navbar: a small All chip, then the pages of [tab] (its kinds of
 * effects) by their short names; [shown] is lit ([all]: All, every page's categories). The jump
 * strip beside the grid then lists only the categories of that page. One row, the spare room
 * spread over the chips; scrolls sideways only if the names do not fit.
 */
@Composable
fun FxPageBar(tab: Int, shown: FxPage, all: Boolean = false, onAll: () -> Unit = {}, arrow: Boolean = true, onPage: (FxPage) -> Unit) {
    val pages = FxPage.of(tab)
    MenuPageBar(pages.map { it.short }, pages.indexOf(shown), all, onAll, arrow) { onPage(pages[it]) }
}

/**
 * A menu's sub navbar ([FxPageBar], the motion menu's pages): a small All chip, then the pages by
 * their short names [shorts], after an [arrow] from the tab they belong to; page [shown] is lit
 * ([all]: All) and scrolled into view. Nothing for fewer than two pages.
 */
@Composable
fun MenuPageBar(shorts: List<String>, shown: Int, all: Boolean, onAll: () -> Unit, arrow: Boolean = true, onPage: (Int) -> Unit) {
    if (shorts.size < 2) return
    // the chips: name, lit, tap
    val chips = listOf(Chip("All", all, onAll)) + shorts.mapIndexed { i, n -> Chip(n, !all && i == shown) { onPage(i) } }
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    if (arrow) Icon(Icons.Filled.KeyboardArrowRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f)) {
        val textStyle = androidx.compose.ui.text.TextStyle(fontSize = PAGE_CHIP_TEXT, fontWeight = FontWeight.SemiBold)
        val widths = chips.map { c -> PAGE_CHIP_PAD * 2 + with(density) { measurer.measure(c.label, textStyle, maxLines = 1).size.width.toDp() } }
        val fits = widths.fold(PAGE_CHIP_SPACING * (chips.size - 1)) { a, b -> a + b } <= maxWidth
        // the lit one in the middle, as far as it goes (another tab's or a swipe's page may be out of sight)
        val scroll = rememberScrollState()
        val lit = chips.indexOfFirst { it.on }
        val view = maxWidth
        LaunchedEffect(lit, shorts, view, fits) {
            if (fits || lit < 0) return@LaunchedEffect
            val before = widths.take(lit).fold(PAGE_CHIP_SPACING * lit) { a, b -> a + b }
            scroll.animateScrollTo(with(density) { (before + widths[lit] / 2 - view / 2).roundToPx() }.coerceAtLeast(0))
        }
        Row(
            if (fits) Modifier.fillMaxWidth() else Modifier.horizontalScroll(scroll),
            horizontalArrangement = Arrangement.spacedBy(PAGE_CHIP_SPACING),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            chips.forEachIndexed { i, c -> PageChip(c, i == 0, if (fits) Modifier.weight(widths[i].value) else Modifier) }
        }
    }
    }
}

private class Chip(val label: String, val on: Boolean, val onClick: () -> Unit)

private val PAGE_CHIP_TEXT = 10.5.sp
private val PAGE_CHIP_PAD = 6.dp
private val PAGE_CHIP_SPACING = 0.dp

@Composable
private fun PageChip(c: Chip, first: Boolean, modifier: Modifier) {
    Box(
        modifier.height(28.dp).navTab(c.on, first, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.colorScheme.primary)
            .clickable(onClick = c.onClick)
            .padding(horizontal = PAGE_CHIP_PAD),
        contentAlignment = Alignment.Center,
    ) {
        val ink = if (c.on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        Text(c.label, fontSize = PAGE_CHIP_TEXT, maxLines = 1, softWrap = false, color = ink, fontWeight = if (c.on) FontWeight.SemiBold else FontWeight.Normal)
    }
}

/**
 * The sub navbar's choice one step on from where it is ([dir]: +1 = next, -1 = back), All first:
 * the new page, or null for All; [all] / [shown] as in [FxPageBar]. Stops at the ends (unchanged).
 */
fun swipeFxPage(tab: Int, shown: FxPage, all: Boolean, dir: Int): Pair<Boolean, FxPage> = swipePage(FxPage.of(tab), shown, all, dir)

/** [swipeFxPage] for any sub navbar's [pages] (the motion menu's too). */
fun <P> swipePage(pages: List<P>, shown: P, all: Boolean, dir: Int): Pair<Boolean, P> {
    val at = if (all) 0 else pages.indexOf(shown) + 1
    val to = (at + dir).coerceIn(0, pages.size)
    return if (to == 0) true to shown else false to pages[to - 1]
}

/**
 * Grid of effect types to add, by group, [columns] per row. Tap = add, or try it on the element
 * ([onTry], marked [tried]) and tap the tried one = keep it; hold = all its variants ([onVariants]).
 */
@Composable
fun AddEffectGrid(
    /** Live preview loops per effect type (rendered on the selected image); missing = still rendering. */
    previews: Map<EffectType, com.subspace.stickerlab.anim.FrameStrip> = emptyMap(),
    /** The element the effect is for (text effects only for a Text; the camera gets no text effects). */
    kind: ElementKind? = null,
    columns: Int = 4,
    nav: PickerNav? = null,
    tried: EffectType? = null,
    onTry: ((EffectType) -> Unit)? = null,
    /** Effects › Backgrounds: previews of the variations, the one tried, try / add one (by variation). */
    bgPreviews: Map<Int, com.subspace.stickerlab.anim.FrameStrip> = emptyMap(),
    triedBg: Int? = null,
    onTryBg: ((Int) -> Unit)? = null,
    onPickBg: ((Int) -> Unit)? = null,
    /** The Backgrounds tab was opened (its previews are wanted). */
    onBackgrounds: () -> Unit = {},
    /** The tab shown ([FX_TAB_EFFECTS] …), picked with [FxTabIcons] over the list. */
    tab: Int = FX_TAB_EFFECTS,
    /** The page of that tab shown ([FxPageBar]; null = its first): only its categories are listed. */
    page: FxPage? = null,
    /** The All chip of the sub navbar is on: every page's categories of the tab, in page order. */
    allPages: Boolean = false,
    /** Search text: not blank = the matches of every tab (by name or category). */
    query: String = "",
    /** A tile is held: all variants of the effect, or of the background, are to be shown instead ([VariantsPage]); null = not here. */
    onVariants: ((EffectType) -> Unit)? = null,
    onBgVariants: ((Int) -> Unit)? = null,
    /** All variants are listed among the effects, each in the category it belongs in; null = only the effects. */
    variants: VariantTiles? = null,
    onPick: (EffectType) -> Unit,
) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(90); tick++ } }
    val bs = com.subspace.stickerlab.anim.BgStyles
    val marks = LocalFavorites.current
    val look = LocalFxTileLook.current
    // types that are a variant of another entry are found in that one's variants (a favorite stays listed)
    val everyFx = remember(kind, marks) {
        menuCats(kind).map { (c, l) ->
            c to l.filter { it.type !in com.subspace.stickerlab.data.FxVariants.merged || com.subspace.stickerlab.data.Favorites.fx(it.type) in marks }
        }.filter { it.second.isNotEmpty() }
    }
    // every variant by category; searching: only those named so, beside the effect they are of
    val words = remember(query) { query.trim().lowercase().split(' ').filter { it.isNotEmpty() } }
    val placed = remember(variants == null, look.saved) { if (variants == null) emptyMap() else com.subspace.stickerlab.data.VariantPlaces.byCat(look.saved) }
    val byHead = remember(placed) { placed.values.flatten().groupBy { it.head } }
    fun named(v: com.subspace.stickerlab.data.FxVariant) = v.name.lowercase().let { n -> words.all { it in n } }
    /** The tiles of [specs] with their variants: all of [cat]'s, or (null) those found by the search. */
    fun tiles(cat: FxCat?, specs: List<com.subspace.stickerlab.data.EffectSpec>): List<Any> {
        if (variants == null) return specs
        if (words.isNotEmpty()) return specs.flatMap { s -> listOf(s) + byHead[s.type].orEmpty().filter { named(it.v) } }
        val here = placed[cat].orEmpty()
        if (here.isEmpty()) return specs
        val of = here.groupBy { it.head }; val types = specs.map { it.type }.toSet()
        return specs.flatMap { s -> listOf(s) + of[s.type].orEmpty() } + here.filter { it.head !in types }
    }
    // the plain effect is not the one tried while a variant of it is
    val triedVariant = remember(variants?.tried, look.saved) { variants?.tried?.let { com.subspace.stickerlab.data.VariantPlaces.isVariant(it, look.saved) } == true }
    val plainTried = tried.takeIf { !triedVariant }; val plainBg = triedBg.takeIf { !triedVariant }
    // (with the variants listed there are categories that have nothing else)
    fun listed() = if (placed.isEmpty() || words.isNotEmpty()) everyFx else {
        val fx = everyFx.toMap()
        menuCats(kind).mapNotNull { (c, _) -> fx[c]?.let { c to it } ?: if (placed[c].isNullOrEmpty()) null else c to emptyList() }
    }
    // ready for the search before the first letter
    LaunchedEffect(Unit) { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { MenuIndex.warmFx() } }
    @Composable
    fun bgTiles(indices: List<Int>) = ColumnGrid(
        remember(indices, placed, words) { if (variants == null) indices else indices.flatMap { e -> listOf(e) + com.subspace.stickerlab.data.VariantPlaces.ofStyle(com.subspace.stickerlab.data.ScreenStyles.style(e), look.saved).filter(::named).map { e to it } } }, columns,
    ) { item ->
        if (item is Pair<*, *>) {
            variants?.tile?.invoke(remember(item.first) { com.subspace.stickerlab.data.ScreenStyles.mod(item.first as Int) }, item.second as com.subspace.stickerlab.data.FxVariant)
            return@ColumnGrid
        }
        val entry = item as Int
        val i = com.subspace.stickerlab.data.ScreenStyles.style(entry)
        val st = bs.styles[i]
        PickerTile(
            st.name, favorite = com.subspace.stickerlab.data.Favorites.bg(i) in marks, named = look.names || bgPreviews[i] == null, preview = entry == plainBg, dim = false, picture = Color(st.colors[0]),
            onClick = { if (onTryBg == null || entry == plainBg) onPickBg?.invoke(entry) else onTryBg(entry) },
            onHold = onBgVariants?.let { { it(entry) } },
        ) {
            val frames = bgPreviews[i]
            if (frames == null) {
                Icon(Icons.Filled.Wallpaper, null, Modifier.size(18.dp), tint = Color(st.colors[1]).copy(alpha = 0.7f))
            } else {
                androidx.compose.foundation.Image(frames[tick], st.name, Modifier.fillMaxSize())
            }
        }
    }
    // the favorites among [fx] and [bg] in a section over the others ("Favorites first")
    @Composable
    fun favoriteSection(fx: List<com.subspace.stickerlab.data.EffectSpec>, bg: List<Int>) {
        if (fx.isEmpty() && bg.isEmpty()) return
        PickerSection(0, FAVORITES_TITLE, nav) {
            if (bg.isNotEmpty()) bgTiles(bg)
            if (fx.isNotEmpty()) EffectTiles(tiles(null, fx), columns, previews, tick, plainTried, onTry, onVariants, variants, onPick)
        }
    }
    fun liftFx(l: List<Pair<FxCat, List<com.subspace.stickerlab.data.EffectSpec>>>) =
        if (marks.first) l.flatMap { it.second }.filter { com.subspace.stickerlab.data.Favorites.fx(it.type) in marks }.distinct() else emptyList()
    fun liftBg(l: List<Int>) = if (marks.first) l.filter { com.subspace.stickerlab.data.Favorites.bg(it) in marks } else emptyList()
    val favoriteGroup = listOf(FAVORITES_TITLE to Icons.Filled.Star)
    val q = query.trim().lowercase()
    if (q.isNotEmpty()) {
        // searching: the matches of all tabs, by name or by their group's / category's name
        LaunchedEffect(Unit) { onBackgrounds() }
        // a match's category with its page, so it can be found again without searching
        fun found(c: FxCat) = if (FxPage.of(c.tab).size > 1) "${c.page.label} › ${c.label}" else c.label
        val all = listed()
        // once per text typed, not for every picture of the previews
        val (fxHits, told) = remember(q, all) {
            val rank = MenuIndex.effects.find(q)
            com.subspace.stickerlab.data.SearchWords.sort(all.filter { (c, _) -> c.tab != FxTab.TEXT || textAllowed(kind) }) { c, s -> rank(c to s) }
                .let { (named, more) -> named to more.take(TOLD_MOST) }
        }
        val (bgHits, overHits) = remember(q) {
            val rank = MenuIndex.backgrounds.find(q); val rankOver = MenuIndex.over.find(q)
            com.subspace.stickerlab.data.SearchWords.sort(bs.ORDER.map { ci -> ci to bs.styles.indices.filter { bs.styles[it].cat == ci } }) { _, i -> rank(i) }.first to
                com.subspace.stickerlab.data.SearchWords.sort(overGroups()) { t, i -> rankOver(t to i) }.first
        }
        val favFx = liftFx(fxHits)
        val favBg = liftBg(bgHits.flatMap { it.second })
        val fx = com.subspace.stickerlab.data.Favorites.without(fxHits, favFx)
        val bgs = com.subspace.stickerlab.data.Favorites.without(bgHits, favBg)
        val at = if (favFx.isEmpty() && favBg.isEmpty()) 0 else 1
        if (nav != null) androidx.compose.runtime.SideEffect {
            nav.groups = favoriteGroup.take(at) + fx.map { (c, _) -> found(c) to catIcon(c) } + bgs.map { (ci, _) -> bs.CATEGORIES[ci] to bgCategoryIcon(ci) } +
                overHits.mapIndexed { i, (t, _) -> t to overIcon(i) } + (if (told.isEmpty()) emptyList() else listOf(TOLD_TITLE to Icons.Filled.Search))
        }
        favoriteSection(favFx, favBg)
        fx.forEachIndexed { i, (c, specs) ->
            PickerSection(at + i, found(c), nav) { EffectTiles(tiles(c, specs), columns, previews, tick, plainTried, onTry, onVariants, variants, onPick) }
        }
        bgs.forEachIndexed { i, (ci, list) ->
            PickerSection(at + fx.size + i, bs.CATEGORIES[ci], nav) { bgTiles(list) }
        }
        overHits.forEachIndexed { i, (t, list) -> PickerSection(at + fx.size + bgs.size + i, "Screen space › $t", nav) { bgTiles(list) } }
        if (told.isNotEmpty()) PickerSection(at + fx.size + bgs.size + overHits.size, TOLD_TITLE, nav) { EffectTiles(tiles(null, told), columns, previews, tick, plainTried, onTry, onVariants, variants, onPick) }
        if (fxHits.isEmpty() && bgHits.isEmpty() && overHits.isEmpty() && told.isEmpty()) Hint("Nothing called \"${query.trim()}\".")
        return
    }
    // tabs (icons in the title row): the normal effects, the backgrounds and the effects only a text has
    val bgTab = tab == FX_TAB_BACKGROUNDS
    val textTab = tab == FX_TAB_TEXT && textAllowed(kind)
    if (bgTab) LaunchedEffect(Unit) { onBackgrounds() }
    if (bgTab) {
        // the page's Background variations by category, then what fills the frame (pattern, weather, particles, frames)
        val pg = shownFxPage(FxTab.BACKGROUNDS, page)
        // (only what the page lists: its favorites as well)
        val cats = if (allPages) FxPage.of(FxTab.BACKGROUNDS).flatMap { BgPages.of(it) } else BgPages.of(pg)
        val fills = listed().filter { if (allPages) it.first.tab == FxTab.BACKGROUNDS else it.first.page == pg }
        val favFx = liftFx(fills)
        val favBg = liftBg(cats.flatMap { ci -> bs.styles.indices.filter { bs.styles[it].cat == ci } })
        val at = if (favFx.isEmpty() && favBg.isEmpty()) 0 else 1
        val variations = com.subspace.stickerlab.data.Favorites.without(cats.map { ci ->
            // (shapes on a grid are Shape pattern's variants of the same name: a favorite stays listed)
            ci to bs.styles.indices.filter { bs.styles[it].cat == ci && (!com.subspace.stickerlab.data.variants.PatternStyles.isSimple(it) || com.subspace.stickerlab.data.Favorites.bg(it) in marks) }
        }.filter { it.second.isNotEmpty() }, favBg)
        val own = com.subspace.stickerlab.data.Favorites.without(fills, favFx)
        // the Cute page: its two main effects first; the Plain page: the gradients
        val main = { c: FxCat -> !allPages && pg == FxPage.BG_CUTE || c == FxCat.GRADIENT_BGS }
        val (mine, after) = own.partition { main(it.first) }; val shown = variations
        if (nav != null) androidx.compose.runtime.SideEffect {
            nav.groups = favoriteGroup.take(at) + (mine.map { (c, _) -> c.label to catIcon(c) }) + shown.map { (i, _) -> bs.CATEGORIES[i] to bgCategoryIcon(i) } + after.map { (c, _) -> c.label to catIcon(c) }
        }
        favoriteSection(favFx, favBg)
        mine.forEachIndexed { i, (c, specs) ->
            PickerSection(at + i, c.label, nav) { EffectTiles(tiles(c, specs), columns, previews, tick, plainTried, onTry, onVariants, variants, onPick) }
        }
        shown.forEachIndexed { i, (ci, list) ->
            PickerSection(at + mine.size + i, bs.CATEGORIES[ci], nav) { bgTiles(list) }
        }
        after.forEachIndexed { i, (c, specs) ->
            PickerSection(at + shown.size + i, c.label, nav) { EffectTiles(tiles(c, specs), columns, previews, tick, plainTried, onTry, onVariants, variants, onPick) }
        }
        Hint("Backgrounds fill the frame behind the element (Blend: Over lays them on top). Tap one to try it; tap it again or ✓ to keep it." + if (onVariants != null) " Hold it to see all its variants." else "")
        return
    }
    // Bones are added from the Motion tab; backgrounds, decals and text effects have their own tabs
    val decalTab = tab == FX_TAB_DECALS
    val screenTab = tab == FX_TAB_SCREEN
    val borderTab = tab == FX_TAB_BORDERS
    val shownTab = when { textTab -> FxTab.TEXT; decalTab -> FxTab.DECALS; screenTab -> FxTab.SCREEN; borderTab -> FxTab.BORDERS; else -> FxTab.EFFECTS }
    // only the categories of the page picked in the sub navbar
    val pg = shownFxPage(shownTab, page)
    val inPages = if (allPages) {
        val order = FxPage.of(shownTab)
        listed().filter { it.first.page in order }.sortedBy { order.indexOf(it.first.page) }
    } else listed().filter { it.first.page == pg }
    // (the favorites of the page shown, not of the others)
    val favs = liftFx(inPages)
    val at = if (favs.isEmpty()) 0 else 1
    val groups = com.subspace.stickerlab.data.Favorites.without(inPages, favs)
    // the background styles that go over the picture
    val overs = if (screenTab && (allPages || pg == FxPage.SC_OVER)) overGroups() else emptyList()
    if (nav != null) androidx.compose.runtime.SideEffect { nav.groups = favoriteGroup.take(at) + groups.map { (c, _) -> c.label to catIcon(c) } + overs.mapIndexed { i, (t, _) -> t to overIcon(i) } }
    favoriteSection(favs, emptyList())
    if (overs.isNotEmpty()) LaunchedEffect(Unit) { onBackgrounds() }
    groups.forEachIndexed { i, (c, specs) ->
        PickerSection(at + i, c.label, nav) { EffectTiles(tiles(c, specs), columns, previews, tick, plainTried, onTry, onVariants, variants, onPick) }
    }
    overs.forEachIndexed { i, (t, list) -> PickerSection(at + groups.size + i, t, nav) { bgTiles(list) } }
    if (borderTab) Hint("Borders are drawn around the frame and cut off the element outside them (turn off Cut off outside to keep it). Their blend mode applies to the border itself. Tap one to try it; tap it again or ✓ to keep it." + if (onVariants != null) " Hold it to see all its variants." else "")
    else if (screenTab) Hint("Screen space effects sit on the screen, not in the scene: camera moves and zooms do not move or cut them. Tap one to try it; tap it again or ✓ to keep it." + if (onVariants != null) " Hold it to see all its variants." else "")
    else if (decalTab) Hint("Decals are drawn on or around the element (move them with the anchor). Tap one to try it; tap it again or ✓ to keep it." + if (onVariants != null) " Hold it to see all its variants." else "")
    else Hint("Tap an effect to try it on the element (orange); tap it again or ✓ to keep it, X to drop it." + if (onVariants != null) " Hold it to see all its variants." else "")
}

const val FX_TAB_EFFECTS = FxTab.EFFECTS
const val FX_TAB_BACKGROUNDS = FxTab.BACKGROUNDS
const val FX_TAB_TEXT = FxTab.TEXT
const val FX_TAB_DECALS = FxTab.DECALS
const val FX_TAB_SCREEN = FxTab.SCREEN
const val FX_TAB_BORDERS = FxTab.BORDERS

/**
 * The add menu's categories with their effects: without Bones (added from the Motion tab) and the
 * Background effect (its variations are tiles of their own).
 */
internal fun menuCats(kind: ElementKind?): List<Pair<FxCat, List<com.subspace.stickerlab.data.EffectSpec>>> =
    FxCategories.byCat.map { (c, l) -> c to l.filter { it.type != EffectType.BEND && it.type != EffectType.BACKGROUND } }.filter { it.second.isNotEmpty() }

/** The Text tab only where text effects work: a Text (or an FX Bundle, which may hold texts). */
private fun textAllowed(kind: ElementKind?) = kind == ElementKind.TEXT || kind == ElementKind.FX_BUNDLE

/** The tab the add-effect menu opens on for [kind]: a Background on the backgrounds. */
fun defaultFxTab(kind: ElementKind?) = if (kind == ElementKind.BACKGROUND) FX_TAB_BACKGROUNDS else FX_TAB_EFFECTS

/** [tab] as shown for [kind] (the Text tab falls back to Effects where texts have no effects). */
fun shownFxTab(tab: Int, kind: ElementKind?) = if (tab == FX_TAB_TEXT && !textAllowed(kind)) FX_TAB_EFFECTS else tab

/** The add-effect menu's main categories as a dropdown: Effects, Decals, Backgrounds, Text (where allowed). */
@Composable
fun FxTabIcons(kind: ElementKind?, tab: Int, onTab: (Int) -> Unit) = MenuTabIcons(fxTabs(kind), shownFxTab(tab, kind), onTab)

/** The same as a row of icons, all in sight, for the menu's top bar; [lit] false: none is shown (searching all of them); no wider than [most]. */
@Composable
internal fun FxTabRow(kind: ElementKind?, tab: Int, lit: Boolean, most: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, onTab: (Int) -> Unit) {
    val tabs = fxTabs(kind)
    val wide = (most / tabs.size).coerceIn(17.dp, 30.dp)
    val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    Row(modifier.height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        tabs.forEachIndexed { n, (i, icon, label) ->
            val c = TAB_PASTELS[n % TAB_PASTELS.size]
            val on = lit && i == shownFxTab(tab, kind)
            Box(
                Modifier.size(wide, 34.dp).clip(RoundedCornerShape(8.dp)).then(if (on) Modifier.background(c) else Modifier)
                    .clickable(onClickLabel = label) { onTab(i) },
                contentAlignment = Alignment.Center,
            ) { Icon(icon, "Category: $label", Modifier.size(minOf(19.dp, wide - 1.dp)), tint = if (on) lerp(c, Color.Black, 0.75f) else if (light) lerp(c, Color.Black, 0.5f) else c) }
        }
    }
}

private fun fxTabs(kind: ElementKind?) = listOfNotNull(
        Triple(FX_TAB_EFFECTS, Icons.Filled.AutoAwesome, "Effects"),
        Triple(FX_TAB_DECALS, Icons.Filled.EmojiEmotions, "Decals"),
        Triple(FX_TAB_BACKGROUNDS, Icons.Filled.Wallpaper, "Backgrounds"),
        Triple(FX_TAB_SCREEN, Icons.Filled.Videocam, "Screen space"),
        Triple(FX_TAB_BORDERS, Icons.Filled.BorderOuter, "Borders"),
        if (textAllowed(kind)) Triple(FX_TAB_TEXT, Icons.Filled.TextFields, "Text effects") else null,
    )

/** The pastel colors of an add menu's main categories, in their order. */
private val TAB_PASTELS = listOf(
    Color(0xFFC9B6FF), // lavender
    Color(0xFFFFC2D6), // pink
    Color(0xFFB0DCFF), // sky
    Color(0xFFB5EBC8), // mint
    Color(0xFFFFD6A8), // peach
    Color(0xFFF6ECA0), // butter
)

/**
 * A menu's main categories ([tabs]: index, icon, label) as a dropdown: the button is the icon of the
 * one [shown] in its pastel color, a tap lists them all by name.
 */
@Composable
fun MenuTabIcons(tabs: List<Triple<Int, ImageVector, String>>, shown: Int, onTab: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val at = tabs.indexOfFirst { it.first == shown }.coerceAtLeast(0)
    val pastel = TAB_PASTELS[at % TAB_PASTELS.size]
    val ink = lerp(pastel, Color.Black, 0.75f)
    // pastel icons vanish on a light menu: a deeper shade of them there
    val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    Box {
        Row(
            Modifier.height(30.dp).clip(RoundedCornerShape(15.dp)).background(pastel).clickable { open = true }.padding(start = 9.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(tabs[at].second, "Category: ${tabs[at].third}", Modifier.size(18.dp), tint = ink)
            Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp), tint = ink)
        }
        DropdownMenu(open, { open = false }) {
            tabs.forEachIndexed { n, (i, icon, label) ->
                val c = TAB_PASTELS[n % TAB_PASTELS.size]
                DropdownMenuItem(
                    leadingIcon = { Icon(icon, null, Modifier.size(18.dp), tint = if (light) lerp(c, Color.Black, 0.5f) else c) },
                    text = { Text(label, fontSize = 13.sp, fontWeight = if (i == shown) FontWeight.Bold else FontWeight.Normal) },
                    onClick = { open = false; onTab(i) },
                    modifier = Modifier.height(40.dp),
                )
            }
        }
    }
}

/** A small search field for the add menus' second row; [placeholder] shows while it is empty. */
@Composable
fun MenuSearchField(
    query: String, onQuery: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    /** Typing starts as soon as it shows (it was opened to search). */
    focus: Boolean = false,
    /** Typing ended. */
    onDone: () -> Unit = {},
) {
    val focuser = remember { androidx.compose.ui.focus.FocusRequester() }
    if (focus) LaunchedEffect(Unit) { runCatching { focuser.requestFocus() } }
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.height(28.dp).clip(RoundedCornerShape(8.dp))
            .border(1.dp, if (query.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
            .padding(start = 6.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, null, Modifier.size(14.dp), tint = ink)
        Spacer(Modifier.width(4.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) Text(placeholder, fontSize = 11.sp, color = ink.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                query, onQuery, singleLine = true,
                keyboardOptions = com.subspace.stickerlab.ui.common.submitOptions(search = true), keyboardActions = com.subspace.stickerlab.ui.common.submitActions(onDone),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().focusRequester(focuser).typeAboveKeyboard(placeholder, query, onQuery, keyboardOptions = com.subspace.stickerlab.ui.common.submitOptions(search = true), onDone = onDone),
            )
        }
        if (query.isNotEmpty()) {
            Box(Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)).clickable { onQuery("") }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Close, "Clear", Modifier.size(14.dp), tint = ink)
            }
        }
    }
}

/**
 * The blend mode every effect added or tried from the add-effect menu gets ([blend]; null = each
 * effect's own), in the menu's title row: a tap opens the menu of them. [tried]: the effect being
 * tried for the modes given (null: none), its previews can be switched on in the menu; [ownBlend]: the mode it has by itself.
 * It is as wide as [modifier] makes it.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun FxBlendButton(blend: ModBlend?, tried: (List<ModBlend>) -> BlendTarget? = { null }, ownBlend: ModBlend? = null, modifier: Modifier = Modifier, onBlend: (ModBlend?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val on = blend != null
    Box(modifier, propagateMinConstraints = true) {
        Text(
            blend?.label ?: "Blend",
            fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
            color = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.height(34.dp).clip(RoundedCornerShape(8.dp))
                .then(
                    if (on) Modifier.background(MaterialTheme.colorScheme.secondaryContainer)
                    else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
                )
                .combinedClickable(
                    onClickLabel = "Blend modes",
                    onClick = { open = !open },
                )
                .wrapContentHeight(Alignment.CenterVertically)
                .padding(horizontal = 8.dp),
        )
        val modes = ModBlend.entries.filter { it.general }
        val target = if (open) tried(modes) else null
        val pv = if (target != null) blendPreviewUi(true, target) else null
        // Auto (each effect's own mode) looks as that mode does
        val pics = pv?.previews?.let { p -> p[modes.indexOf(ownBlend)]?.let { own -> p + (-1 to own) } ?: p }
        com.subspace.stickerlab.ui.common.BlendMenu(
            open, { open = false }, modes.map { it.label }, blend?.let { modes.indexOf(it) } ?: -1, "Blend for new effects",
            first = "Auto",
            previews = pics, showPreviews = pv?.show == true, onShowPreviews = pv?.setShow,
        ) { i ->
            onBlend(modes.getOrNull(i))
        }
    }
}

/** Searching: the effects only whose description fits, under all others; and how many of them at most. */
private const val TOLD_TITLE = "By description"
private const val TOLD_MOST = 90

/** Effect types ([com.subspace.stickerlab.data.EffectSpec]) and variants ([com.subspace.stickerlab.data.PlacedVariant]) as tiles of the add menu, with their live previews (frame [tick]). */
@Composable
private fun EffectTiles(
    items: List<Any>, columns: Int,
    previews: Map<EffectType, com.subspace.stickerlab.anim.FrameStrip>, tick: Int,
    tried: EffectType?, onTry: ((EffectType) -> Unit)?, onVariants: ((EffectType) -> Unit)?, variants: VariantTiles?, onPick: (EffectType) -> Unit,
) = ColumnGrid(items, columns) { s ->
    if (s is com.subspace.stickerlab.data.PlacedVariant) { variants?.tile?.invoke(remember(s.head) { com.subspace.stickerlab.data.Effect.create(s.head) }, s.v); return@ColumnGrid }
    s as com.subspace.stickerlab.data.EffectSpec
    val look = LocalFxTileLook.current
    val tile = LocalEffectTile.current
    androidx.compose.runtime.DisposableEffect(s.type) { tile(s.type, true); onDispose { tile(s.type, false) } }
    PickerTile(
        s.label, count = if (look.counts) remember(s.type, look.saved) { com.subspace.stickerlab.data.FxVariants.count(s.type, look.saved) } else 0,
        // (without a picture the name is all there is to go by)
        named = look.names || previews[s.type] == null,
        favorite = com.subspace.stickerlab.data.Favorites.fx(s.type) in LocalFavorites.current, preview = s.type == tried, dim = false, picture = Color.Transparent,
        // tap = try it (tap it again = keep it); hold = all its variants
        onClick = { if (onTry == null || s.type == tried) onPick(s.type) else onTry(s.type) },
        onHold = onVariants?.let { { it(s.type) } },
    ) {
        Box(Modifier.fillMaxSize().background(CheckerBrush), contentAlignment = Alignment.Center) {
            val frames = previews[s.type]
            if (frames == null) {
                Icon(Icons.Filled.AutoAwesome, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.5f))
            } else {
                androidx.compose.foundation.Image(frames[tick % 12 * frames.size / 12], s.label, Modifier.fillMaxSize())
            }
        }
    }
}

/** The Screen space tab's background styles ([com.subspace.stickerlab.data.ScreenStyles]) as menu entries. */
internal fun overGroups() = com.subspace.stickerlab.data.ScreenStyles.GROUPS.map { (t, l) -> t to l.map { it + com.subspace.stickerlab.data.ScreenStyles.OVER } }
private fun overIcon(i: Int) = listOf(Icons.Filled.Thunderstorm, Icons.Filled.WbSunny, Icons.Filled.BrokenImage, Icons.Filled.Celebration)[i % 4]

/** The jump strip's icon of a background category ([com.subspace.stickerlab.anim.BgStyles.CATEGORIES]). */
private fun bgCategoryIcon(i: Int): androidx.compose.ui.graphics.vector.ImageVector = when (i) {
    0 -> Icons.Filled.ViewWeek
    1 -> Icons.Filled.BubbleChart
    2 -> Icons.Filled.GridOn
    3 -> Icons.Filled.WbSunny
    4 -> Icons.Filled.Waves
    5 -> Icons.Filled.Cloud
    6 -> Icons.Filled.Hive
    7 -> Icons.Filled.Favorite
    8 -> Icons.Filled.Album
    9 -> Icons.Filled.NightsStay
    10 -> Icons.Filled.FormatColorFill
    11 -> Icons.Filled.ShowChart
    12 -> Icons.Filled.Category
    13 -> Icons.Filled.Visibility
    14 -> Icons.Filled.TagFaces
    15 -> Icons.Filled.Checkroom
    16 -> Icons.Filled.Park
    17 -> Icons.Filled.Memory
    18 -> Icons.Filled.Cyclone
    19 -> Icons.Filled.Celebration
    20 -> Icons.Filled.AutoAwesome
    21 -> Icons.Filled.Opacity
    22 -> Icons.Filled.Icecream
    23 -> Icons.Filled.Thunderstorm
    24 -> Icons.Filled.Diamond
    25 -> Icons.Filled.ChatBubble
    26 -> Icons.Filled.Radar
    27 -> Icons.Filled.Spa
    28 -> Icons.Filled.BrokenImage
    29 -> Icons.Filled.Contrast
    else -> Icons.Filled.Wallpaper
}

/** A light checkerboard so transparent previews read as transparent. */
internal val CheckerBrush = androidx.compose.ui.graphics.Brush.linearGradient(
    listOf(androidx.compose.ui.graphics.Color(0xFF3A3A44), androidx.compose.ui.graphics.Color(0xFF2A2A32)),
)

/**
 * Which stops a Gradient effect uses: its own, or a global Gradient variable (Inputs tab; editing
 * the stops here then changes it for everything that uses it), or a new one made from these.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GradientVariableRow(m: com.subspace.stickerlab.data.Effect, elId: String, vm: EditorViewModel) {
    val doc = vm.ui.collectAsState().value.doc
    val vars = doc.variables.filter { it.type == com.subspace.stickerlab.data.VarType.GRADIENT }
    val global = vars.firstOrNull { it.id == m.gradientVar }
    var naming by remember(m.id) { mutableStateOf(false) }
    Text("Global", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FilterChip(global == null, { vm.setEffectGradientVar(elId, m.id, null) }, label = { Text("Own", fontSize = 11.sp) }, modifier = Modifier.height(28.dp).toggleMark(global == null))
        vars.forEach { v ->
            FilterChip(
                global?.id == v.id, { vm.setEffectGradientVar(elId, m.id, v.id) },
                label = { Text("🌐 " + v.name, fontSize = 11.sp) }, modifier = Modifier.height(28.dp).toggleMark(global?.id == v.id),
                leadingIcon = { GradientSwatch(v.gradient, Modifier.size(width = 18.dp, height = 10.dp)) },
            )
        }
        FilterChip(naming, { naming = !naming }, label = { Text("+ New global", fontSize = 11.sp) }, modifier = Modifier.height(28.dp).toggleMark(naming))
    }
    if (naming) {
        NameAndCreate(com.subspace.stickerlab.data.Variables.freeName(doc, com.subspace.stickerlab.data.VarType.GRADIENT), "Make global") { name ->
            vm.modGradientToVariable(elId, m.id, name); naming = false
        }
    }
    if (global != null) Hint("Global gradient \"${global.name}\": editing the stops here changes everything that uses it (also in Library › Globals).")
}
