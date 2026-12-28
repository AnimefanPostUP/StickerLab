package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.holdHint
import com.subspace.stickerlab.data.squishNow
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Grid4x4
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.subspace.stickerlab.anim.WeightOp
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.MotionSpecs
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.HoverPanel
import com.subspace.stickerlab.ui.common.SegmentedBar
import kotlin.math.roundToInt

/** The test animations of the split view ("own" = the element's own motion). */
private val TEST_MOTIONS = listOf("own", "bounce", "shake", "wobble", "hover", "swing", "jelly", "squeeze", "spin", "dash", "punch", "figure8")

private fun testLabel(n: String) = if (n == "own") "Own motion" else MotionSpecs.spec(n)?.label ?: n.replaceFirstChar { it.uppercase() }

/** Green = more, red = less; on springiness yellow = more. */
private val PLUS_GREEN = Color(0xFF2E7D32)
private val PLUS_YELLOW = Color(0xFFF9A825)
private val MINUS_RED = Color(0xFFC62828)

/**
 * The Bone Editor: the element with the bones on its own (the scene optional), still. The tools sit in a
 * narrow rail on one side (modes on top, then the mode's tools, then its sliders, upright);
 * lock, bones and settings at the top right; with the bone system unlocked a handle at the bottom
 * right drags the element and lets its bones swing (live physics, back when let go). The
 * split view plays the element with a test motion above the bone system (own zoom and pan each).
 */
@Composable
fun BoneEditor(
    ui: EditorUi,
    vm: EditorViewModel,
    prefs: AppSettings,
    frame: ImageBitmap?,
    overlay: Overlay,
    rendering: Boolean,
    background: com.subspace.stickerlab.data.PreviewBackground,
    custom: Color,
    matte: Color,
    modifier: Modifier = Modifier,
) {
    val tool = ui.boneTool ?: return
    val el = ui.doc.element(tool.elementId) ?: return
    val physShift by vm.physShift.collectAsStateWithLifecycle()
    var settingsOpen by remember { mutableStateOf(false) }
    // several are picked from now on (a hold): felt too
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    androidx.compose.runtime.LaunchedEffect(tool.multi) { if (tool.multi) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) }
    var editView by remember { mutableStateOf(PreviewView(zoom = 0.8f)) }
    var testView by remember { mutableStateOf(PreviewView()) }
    // where the frame, the edit view and the trash are on screen; the joint being dragged out of the "+"
    var frameRoot by remember { mutableStateOf(Rect.Zero) }
    var editBounds by remember { mutableStateOf(Rect.Zero) }
    var trashRoot by remember { mutableStateOf(Rect.Zero) }
    var trashHot by remember { mutableStateOf(false) }
    var jointGhost by remember { mutableStateOf<Offset?>(null) }
    var rootPos by remember { mutableStateOf(Offset.Zero) }
    val limit = vm.boneLimit(el)
    // the brush size slider held: its circle over the middle of the bone view (a moment longer after letting go)
    var sizeHeld by remember { mutableStateOf(false) }
    var sizeShown by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(sizeHeld) {
        if (sizeHeld) sizeShown = true else { kotlinx.coroutines.delay(700); sizeShown = false }
    }

    // landscape: the split view's halves side by side
    val landscape = LocalLandscape.current
    Box(modifier.fillMaxSize().onGloballyPositioned { rootPos = it.positionInRoot() }) {
        Row(Modifier.fillMaxSize()) {
            val rail: @Composable () -> Unit = {
                BoneRail(
                    tool, el, limit, trashHot, vm,
                    onJointDrag = { jointGhost = it },
                    onJointDrop = { root ->
                        // anywhere on the edit view, also outside the frame
                        if (editBounds.contains(root) && frameRoot.width > 0f) {
                            vm.addJointAt((root.x - frameRoot.left) / frameRoot.width, (root.y - frameRoot.top) / frameRoot.height)
                        }
                    },
                    onJointTap = {
                        // a tap on "+": a joint in the middle of what is shown
                        if (frameRoot.width > 0f) {
                            val c = editBounds.center
                            vm.addJointAt((c.x - frameRoot.left) / frameRoot.width, (c.y - frameRoot.top) / frameRoot.height)
                        }
                    },
                    onTrashRect = { trashRoot = it },
                    onSizePreview = { sizeHeld = it },
                )
            }
            if (!prefs.boneToolsRight) rail()
            Column(Modifier.weight(1f).fillMaxHeight()) {
                val animating = tool.mode == BoneMode.ANIMATE
                val split = prefs.boneSplit && !animating
                val testPane: @Composable (Modifier) -> Unit = { m ->
                    Box(m) { TestView(vm, prefs, el, background, custom, matte, testView) { testView = it } }
                }
                if (split && !landscape) {
                    testPane(Modifier.weight(1f).fillMaxWidth())
                    HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
                Row(Modifier.weight(1f).fillMaxWidth()) {
                if (split && landscape) {
                    testPane(Modifier.weight(1f).fillMaxHeight())
                    androidx.compose.material3.VerticalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
                Box(Modifier.weight(1f).fillMaxHeight().onGloballyPositioned { editBounds = it.boundsInRoot() }) {
                    PreviewCanvas(
                        frame = frame, source = null, eyedrop = false,
                        background = background, custom = custom, matte = matte,
                        overlay = overlay,
                        boneActive = true,
                        onBones = { ev, nx, ny ->
                            val root = Offset(frameRoot.left + nx * frameRoot.width, frameRoot.top + ny * frameRoot.height)
                            val overTrash = vm.boneDragging && trashRoot.contains(root)
                            trashHot = overTrash && ev != BoneEvent.UP && ev != BoneEvent.CANCEL
                            if (ev == BoneEvent.UP && overTrash) vm.boneDropOnTrash() else vm.boneGesture(ev, nx, ny)
                        },
                        onFrameRect = { frameRoot = it },
                        showBones = bonesShown(prefs, tool.mode),
                        unlocked = true, view = editView, onView = { editView = it },
                        onTap = {}, onPick = { _, _ -> },
                        shift = physShift,
                    )
                    BoneViewButtons(tool, prefs, vm, editView, onFit = { editView = PreviewView(zoom = 0.8f) }, onSettings = { settingsOpen = !settingsOpen })
                    if (rendering) {
                        androidx.compose.material3.CircularProgressIndicator(Modifier.align(Alignment.TopStart).padding(10.dp).size(18.dp), strokeWidth = 2.dp)
                    }
                    if (sizeShown && frameRoot.width > 0f) {
                        val rad = tool.radius * frameRoot.width
                        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                            drawCircle(Color.White.copy(alpha = 0.18f), rad, center)
                            drawCircle(Color.Black.copy(alpha = 0.45f), rad, center, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
                            drawCircle(Color.White, rad, center, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                        }
                    }
                    ModeHint(tool, el.boneSystem, Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 8.dp, end = 72.dp))
                    if (!tool.locked && !animating) PhysicsKnob(vm, frameRoot.width, Modifier.align(Alignment.BottomEnd).padding(10.dp))
                    // recording: a red frame round the view
                    if (animating && tool.record) Box(Modifier.matchParentSize().border(3.dp, RECORD_RED))
                }
                }
                if (animating) BoneTimeline(tool, el, ui.doc, vm)
            }
            if (prefs.boneToolsRight) rail()
        }
        jointGhost?.let { g ->
            Box(
                Modifier.offset { IntOffset((g.x - rootPos.x).roundToInt() - 30, (g.y - rootPos.y).roundToInt() - 30) }
                    .size(20.dp).clip(CircleShape).background(Color.White).border(3.dp, Color(0xFFFFB300), CircleShape),
            )
        }
        HoverPanel(
            visible = settingsOpen,
            onClose = { settingsOpen = false },
            modifier = if (landscape) Modifier.align(Alignment.BottomEnd).width(sidePanelWidth(prefs)) else Modifier.align(Alignment.BottomCenter),
            height = settingsHeight(prefs, landscape),
            onHeight = { keepSettingsHeight(vm.appPrefs, landscape, it) },
            edge = if (landscape) Modifier.sidePanelResize(vm.appPrefs) else null,
            header = { Text("Bone Editor", fontSize = 16.sp, fontWeight = FontWeight.Medium) },
        ) {
            BoneSettings(prefs, vm, ui.doc)
        }
        HoverPanel(
            visible = tool.falloffOpen && tool.mode == BoneMode.WEIGHT && !tool.lasso,
            onClose = { vm.setBoneTool { it.copy(falloffOpen = false) } },
            modifier = if (landscape) Modifier.align(Alignment.BottomEnd).width(sidePanelWidth(prefs)) else Modifier.align(Alignment.BottomCenter),
            header = { Text("Brush falloff", fontSize = 16.sp, fontWeight = FontWeight.Medium) },
        ) {
            FalloffEditor(tool.falloff) { c -> vm.setBoneTool { it.copy(falloff = c) } }
        }
    }
}

/** Top right of the bone view: lock (rest pose / simulated), bones on / off, fit, settings. */
@Composable
private fun BoxScope.BoneViewButtons(tool: BoneTool, prefs: AppSettings, vm: EditorViewModel, view: PreviewView, onFit: () -> Unit, onSettings: () -> Unit) {
    Row(Modifier.align(Alignment.TopEnd).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (view != PreviewView(zoom = 0.8f)) {
            ViewButton(Icons.Filled.CenterFocusStrong, "Fit the frame again", false, onClick = onFit)
        }
        if (tool.mode != BoneMode.ANIMATE) ViewButton(
            if (tool.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
            if (tool.locked) "Locked: rest pose (tap for the simulated pose)" else "Simulated pose: drag the handle (tap to lock in the rest pose)",
            tool.locked,
            onClick = { vm.setBonesLocked(!tool.locked) },
        )
        // (while placing bones they always show)
        if (tool.mode != BoneMode.BONES) ViewButton(
            if (prefs.boneShowBones) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
            if (prefs.boneShowBones) "Hide the bones" else "Show the bones", prefs.boneShowBones,
            onClick = { vm.appPrefs.update { it.copy(boneShowBones = !it.boneShowBones) } },
        )
        ViewButton(Icons.Filled.Menu, "Bone Editor settings", false, onClick = onSettings)
    }
}

/** The physics handle: drag it and the element follows, its bones swing; let go and it springs back. */
@Composable
private fun PhysicsKnob(vm: EditorViewModel, frameWidth: Float, modifier: Modifier) {
    val fw by rememberUpdatedState(frameWidth)
    var held by remember { mutableStateOf(false) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(56.dp).clip(CircleShape)
                .background(if (held) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.tertiaryContainer)
                .border(2.dp, MaterialTheme.colorScheme.tertiary, CircleShape)
                .pointerInput(Unit) {
                    var total = Offset.Zero
                    detectDragGestures(
                        onDragStart = { total = Offset.Zero; held = true },
                        onDragEnd = { held = false; vm.physicsRelease() },
                        onDragCancel = { held = false; vm.physicsRelease() },
                    ) { ch, d ->
                        ch.consume()
                        total += d
                        if (fw > 0f) vm.physicsDrag(total.x / fw, total.y / fw)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.PanTool, "Drag to shake the element (live physics)", Modifier.size(24.dp),
                tint = if (held) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
        Text("Drag", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A short hint for the mode, over the bottom of the bone view. */
@Composable
private fun ModeHint(tool: BoneTool, boneSystem: BoneSystem, modifier: Modifier) {
    val text = when (tool.mode.takeUnless { tool.multi && tool.picks }) {
        null -> if (tool.mode == BoneMode.PARTS) "Tap areas to pick them or let them go. The sliders set all picked ones." else "Tap bones to pick them or let them go. The sliders set all picked ones."
        BoneMode.BONES -> "Tap empty room for a joint (joined to the selected one). Touch a joint and drag to nudge it (slower than the finger); onto − to delete it. Hold a bone to pick several."
        BoneMode.CUT -> if (tool.connect) "Drag from joint to joint (or tap one, then the other) for a new bone." else "Swipe across bones to cut them."
        BoneMode.BRUSH -> if (tool.lasso) "Draw a line around bones to change them all at once." else "Paint over the bones."
        BoneMode.WIRE -> if (tool.bone == null) "Tap a bone to edit it; hold one to pick several." else "Set the bone's values on the side."
        BoneMode.WEIGHT -> if (!boneSystem.weightsOn) "Painted weights are off: switch them on at the side."
        else if (tool.lasso) when (tool.lassoOp) {
            com.subspace.stickerlab.anim.LassoOp.PIECE -> "Draw around a part to make it stiff: it moves as one piece with the bone that carries most of it."
            com.subspace.stickerlab.anim.LassoOp.BONE -> "Tap a bone to pick it, then draw around the part it should carry."
            com.subspace.stickerlab.anim.LassoOp.SOFT -> "Draw around a part to make it soft again."
        }
        else "Tap a bone to pick it, then paint where it carries the picture."
        BoneMode.PARTS -> when {
            tool.areaDraw == AreaDraw.NEW || (tool.areaDraw == AreaDraw.ADD && tool.part == null) -> "Draw around a part that should be less soft. Tap an area to pick it, hold it to pick several."
            tool.part == null -> "Tap an area to pick it, then draw around what to take away."
            tool.areaDraw == AreaDraw.ADD -> "Draw around what else belongs to the picked area."
            else -> "Draw around what to take away from the picked area."
        }
        BoneMode.SPLIT -> "Draw a line to cut the picture there: bones do not reach across it and its sides come apart. Tap a cut to pick it."
        BoneMode.GRID -> "The picture as a net the bones hold. It bounces with the motion and pulls on bones without keyframes. Unlock and drag the handle to try it."
        BoneMode.ANIMATE -> if (!tool.record) "Tap a bone to pick it. Press record, then grab a bone and move it: it gets a keyframe at the playhead."
        else "Recording: grab a bone and move it (${tool.moveTool.label}). Every bone that moves gets a keyframe at the playhead."
    }
    Surface(shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.5f), contentColor = Color.White, modifier = modifier) {
        Text(text, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 2, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    }
}

/** The split view's upper half: the element alone with a test motion; tap = pause / play. */
@Composable
private fun TestView(
    vm: EditorViewModel, prefs: AppSettings, el: Element,
    background: com.subspace.stickerlab.data.PreviewBackground, custom: Color, matte: Color,
    view: PreviewView, onView: (PreviewView) -> Unit,
) {
    val img by vm.testFrame.collectAsStateWithLifecycle()
    val playing by vm.testPlaying.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        PreviewCanvas(
            frame = img, source = null, eyedrop = false, background = background, custom = custom, matte = matte,
            unlocked = true, view = view, onView = onView,
            onTap = { vm.setTestPlaying(!playing) }, onPick = { _, _ -> },
        )
        var open by remember { mutableStateOf(false) }
        Box(Modifier.align(Alignment.TopStart).padding(6.dp)) {
            Surface(
                shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.height(34.dp).clip(RoundedCornerShape(18.dp)).clickable { open = true },
            ) {
                Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(motionIcon(prefs.boneTestMotion), null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(testLabel(prefs.boneTestMotion), fontSize = 12.sp)
                    Icon(Icons.Filled.ArrowDropDown, "Test animation", Modifier.size(20.dp))
                }
            }
            DropdownMenu(open, { open = false }) {
                TEST_MOTIONS.forEach { n ->
                    DropdownMenuItem(
                        text = { Text(testLabel(n) + if (n == "own" && !el.motion.anyOn) " (none)" else "") },
                        leadingIcon = { Icon(motionIcon(n), null, Modifier.size(18.dp)) },
                        onClick = { open = false; vm.appPrefs.update { it.copy(boneTestMotion = n) } },
                    )
                }
            }
        }
        Row(Modifier.align(Alignment.TopEnd).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!view.isDefault) ViewButton(Icons.Filled.CenterFocusStrong, "Fit", false, onClick = { onView(PreviewView()) })
            ViewButton(
                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pause" else "Play", false,
                onClick = { vm.setTestPlaying(!playing) },
            )
        }
        Surface(
            shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.5f), contentColor = Color.White,
            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
        ) {
            Text("Speed ×%.2f · frames ×%.2f".format(prefs.boneSpeed, prefs.boneFrames), fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
        }
    }
}

/** The settings hover panel of the Bone Editor. */
@Composable
private fun ColumnScope.BoneSettings(prefs: AppSettings, vm: EditorViewModel, doc: com.subspace.stickerlab.data.AnimDoc) {
    CompactToggle("Split screen (animated on top, in landscape on the left)", prefs.boneSplit) { v -> vm.appPrefs.update { it.copy(boneSplit = v) } }
    CompactToggle("Show the scene around it", prefs.boneShowScene) { v -> vm.appPrefs.update { it.copy(boneShowScene = v) } }
    CompactToggle("Hide its children", prefs.boneHideChildren) { v -> vm.appPrefs.update { it.copy(boneHideChildren = v) } }
    CompactToggle("Show the bones (in Bones mode they always show)", prefs.boneShowBones) { v -> vm.appPrefs.update { it.copy(boneShowBones = v) } }
    Text("Tools", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
    SegmentedBar(listOf("Left side", "Right side"), if (prefs.boneToolsRight) 1 else 0, Modifier.fillMaxWidth()) { i ->
        vm.appPrefs.update { it.copy(boneToolsRight = i == 1) }
    }
    CompactSlider(
        "Playback speed", prefs.boneSpeed, 0.25f..3f, 1f, { v -> vm.appPrefs.update { it.copy(boneSpeed = v) } }, {},
        valueText = { v -> "×%.2f".format(v) },
    )
    CompactSlider(
        "Frame count", prefs.boneFrames, 0.5f..4f, 1f, { v -> vm.appPrefs.update { it.copy(boneFrames = v) } }, {},
        valueText = { v -> "×%.2f (%d frames)".format(v, (doc.output.frames * v).roundToInt().coerceIn(4, 240)) },
    )
    CompactSlider(
        "Joint drag", prefs.boneJointSpeed, 0.1f..1f, 0.25f, { v -> vm.appPrefs.update { it.copy(boneJointSpeed = v) } }, {},
        valueText = { v -> "%.0f%% of the finger".format(v * 100) },
    )
    Hint("Speed and frames only change the split view's test animation and the physics handle, not the export. Joint drag: a dragged joint moves by this share of your finger's way, for fine placing.")
}

// ---- the side rail ---------------------------------------------------------------------------

/** Width of the side rail (like the mini hierarchy). */
private val RAIL = 96.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoneRail(
    tool: BoneTool,
    el: Element,
    limit: Float?,
    trashHot: Boolean,
    vm: EditorViewModel,
    onJointDrag: (Offset?) -> Unit,
    onJointDrop: (Offset) -> Unit,
    onJointTap: () -> Unit,
    onTrashRect: (Rect) -> Unit,
    onSizePreview: (Boolean) -> Unit,
) {
    val onTool: ((BoneTool) -> BoneTool) -> Unit = vm::setBoneTool
    val boneSystem = el.boneSystem
    val modes: @Composable () -> Unit = {
        // building the bone system (Bones, Wire) | setting it up and moving it (two a row: an odd one out costs the tools a row)
        listOf(listOf(BoneMode.BONES, BoneMode.CUT), listOf(BoneMode.BRUSH, BoneMode.WIRE, BoneMode.PARTS, BoneMode.SPLIT, BoneMode.WEIGHT, BoneMode.ANIMATE, BoneMode.GRID)).forEachIndexed { gi, group ->
            if (gi > 0) HorizontalDivider(Modifier.padding(vertical = 2.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp), maxItemsInEachRow = 2) {
                group.forEach { m ->
                    ModeButton(
                        when (m) {
                            BoneMode.BONES -> Icons.Filled.AccountTree; BoneMode.CUT -> Icons.Filled.Cable
                            BoneMode.BRUSH -> Icons.Filled.Brush; BoneMode.WIRE -> Icons.Filled.Tune
                            BoneMode.WEIGHT -> Icons.Filled.Gradient; BoneMode.ANIMATE -> Icons.Filled.Animation
                            BoneMode.PARTS -> Icons.Filled.Gesture; BoneMode.SPLIT -> Icons.Filled.ContentCut
                            BoneMode.GRID -> Icons.Filled.Grid4x4
                        },
                        m.label, tool.mode == m,
                    ) { onTool { it.copy(mode = m) } }
                }
            }
        }
    }
    val tools: @Composable ColumnScope.() -> Unit = {
        // the mode's tools (scroll when they do not fit)
        Column(
            Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            when (tool.mode) {
                BoneMode.BONES -> if (tool.multi) WireTools(tool, boneSystem, limit, vm) else {
                    BonesTools(tool, trashHot, vm, onJointDrag, onJointDrop, onJointTap, onTrashRect)
                    RailChoice("Show pull", Icons.Filled.Gradient, tool.showPull) { onTool { it.copy(showPull = !it.showPull) } }
                    GapsChoice(el, vm)
                }
                BoneMode.PARTS -> PartTools(tool, el, vm)
                BoneMode.SPLIT -> CutTools(tool, el, vm)
                BoneMode.GRID -> GridTools(el, vm)
                BoneMode.CUT -> {
                    RailChoice("Cut", Icons.Filled.ContentCut, !tool.connect, onPress = true) { onTool { it.copy(connect = false) } }
                    RailChoice("Connect", Icons.Filled.Link, tool.connect, onPress = true) { onTool { it.copy(connect = true) } }
                }
                BoneMode.BRUSH -> {
                    BrushOrLasso(tool, vm)
                    val channels = BrushChannel.entries.filter { it != BrushChannel.LIMIT || limit != null }
                    val painted = tool.brushChannels(limit != null)
                    // tap = paint only this value; hold = paint it too (or not any more)
                    channels.forEach { c ->
                        RailChoice(
                            c.label, null, c in painted, color = channelColor(c), holdMark = c == channels.first(),
                            onLongClick = { onTool { it.toggleChannel(c, limit != null) } },
                        ) { onTool { it.pickChannel(c) } }
                    }
                    if (painted.size > 1) Text("${painted.size} at once", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OpRow(BrushOp.entries.map { it.label }, tool.op.ordinal) { i -> onTool { it.copy(op = BrushOp.entries[i]) } }
                    if (tool.op == BrushOp.RELATIVE) PlusMinus(tool.more, if (painted == listOf(BrushChannel.SPRING)) PLUS_YELLOW else PLUS_GREEN) { v -> onTool { it.copy(more = v) } }
                }
                BoneMode.WIRE -> WireTools(tool, boneSystem, limit, vm)
                BoneMode.WEIGHT -> WeightTools(tool, el, vm)
                BoneMode.ANIMATE -> AnimateTools(tool, boneSystem, vm)
            }
        }
        // the mode's sliders, upright: two per row, rows added as needed (see [railRows])
        val sliders = sliderSet(tool, boneSystem, limit, vm, onSizePreview, el.mods.firstOrNull { it.type == com.subspace.stickerlab.data.EffectType.BEND })
        if (sliders.isNotEmpty()) {
            val rows = railRows(sliders.size)
            val cols = rows.maxOf { it.size }.coerceAtLeast(2)
            Column(
                Modifier.fillMaxWidth().weight(if (rows.size > 1) 2f else 1.3f).padding(top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        row.forEach { i ->
                            val sp = sliders[i]
                            VerticalSlider(sp.label, sp.value, sp.range, sp.color, sp.onChange, sp.onDone, Modifier.weight(1f).fillMaxHeight(), sp.pic, sp.others, sp.text)
                        }
                        // empty slots keep the columns where they are
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
    val rail = Modifier.fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(horizontal = 4.dp, vertical = 6.dp)
    // the modes on top; in landscape, where height is short, beside the tools
    if (LocalLandscape.current) Row(Modifier.width(RAIL * 2).then(rail), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
        ) { modes() }
        Column(
            Modifier.weight(1f).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp), content = tools,
        )
    } else Column(
        Modifier.width(RAIL).then(rail),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        modes()
        HorizontalDivider(Modifier.padding(vertical = 2.dp))
        tools()
    }
}

/**
 * Which sliders (by index) go in which row of the rail: two per row, a row added as needed; past
 * two rows the rows take three each, the ones over four filling the third column (top first), so
 * the first four stay where they were. Beyond six, further rows of three.
 */
internal fun railRows(n: Int): List<List<Int>> {
    if (n <= 4) return (0 until n).chunked(2)
    val rows = mutableListOf(mutableListOf(0, 1), mutableListOf(2, 3))
    var i = 4
    for (r in rows) if (i < n) r += i++
    (i until n).chunked(3).forEach { rows += it.toMutableList() }
    return rows
}

/** One upright slider of the rail. */
private class RailSlider(
    val label: String, val value: Float, val range: ClosedFloatingPointRange<Float>, val color: Color,
    val onChange: (Float) -> Unit, val onDone: () -> Unit, val text: (Float) -> String,
    /** What it does, drawn inside; the values of the others picked with it. */
    val pic: SliderPic, val others: List<Float> = emptyList(),
)

private fun pct(v: Float) = "%.0f%%".format(v * 100)

/** The sliders of the mode: brush strength / size / target, or the picked bone's values. */
@Composable
private fun sliderSet(tool: BoneTool, boneSystem: BoneSystem, limit: Float?, vm: EditorViewModel, onSizePreview: (Boolean) -> Unit, bend: com.subspace.stickerlab.data.Effect?): List<RailSlider> {
    val bendSmooth = bend?.p("smooth") ?: 0.5f
    val grid = com.subspace.stickerlab.anim.GridPhysics.on(bend)
    val onTool: ((BoneTool) -> BoneTool) -> Unit = vm::setBoneTool
    val accent = MaterialTheme.colorScheme.primary
    // Set: the value painted, named and colored as what it is
    fun brush(target: Boolean, targetLo: Float, name: String, color: Color, extra: List<RailSlider> = emptyList()) = listOfNotNull(
        RailSlider("Str", tool.strength, 0.05f..1f, accent, { v -> onTool { it.copy(strength = v) } }, {}, ::pct, SliderPic.STRENGTH),
        if (tool.lasso) null else RailSlider(
            "Size", tool.radius, 0.02f..0.25f, Color(0xFF26A69A),
            { v -> onSizePreview(true); onTool { it.copy(radius = v) } }, { onSizePreview(false) },
            { v -> "%.0f".format(v * 100) }, SliderPic.SIZE,
        ),
        if (target) RailSlider(name, tool.target, targetLo..1f, color, { v -> onTool { it.copy(target = v) } }, {}, ::pct, SliderPic.SHARE) else null,
    ) + extra
    return when (if (tool.picksBones) BoneMode.WIRE else tool.mode) {
        BoneMode.BRUSH -> {
            val chs = tool.brushChannels(limit != null)
            // Set: one target slider per painted value, named and colored as that value
            val targets = if (tool.op != BrushOp.SET) emptyList() else chs.map { c ->
                RailSlider(
                    channelShort(c), tool.targetOf(c), (if (c == BrushChannel.LIMIT) 0.05f else 0f)..1f, channelColor(c),
                    { v -> onTool { it.copy(targets = it.targets + (c to v)) } }, {}, ::pct, channelPic(c),
                )
            }
            brush(false, 0f, "", Color.Unspecified, targets)
        }
        BoneMode.WEIGHT -> if (boneSystem.weightsOn) {
            val bone = boneSystem.carrier(tool.weightBone) ?: ""
            val cut = if (!tool.visibleOnly) emptyList() else listOf(RailSlider("Alpha", tool.cutAt, 0.02f..0.95f, Color(0xFFAB47BC), { v -> onTool { it.copy(cutAt = v) } }, {}, ::pct, SliderPic.ALPHA))
            if (tool.lasso) listOf(RailSlider("Amount", tool.lassoAmount, 0.05f..1f, accent, { v -> onTool { it.copy(lassoAmount = v) } }, {}, ::pct, SliderPic.SHARE)) + cut
            else brush(tool.weightOp == WeightOp.SET, 0f, "Weight", Color(boneSystem.colorOf(bone)), cut)
        } else emptyList()
        BoneMode.WIRE -> {
            val b = boneSystem.bone(tool.bone) ?: return emptyList()
            val picked = boneSystem.bones.filter { it.id in tool.bones }
            fun slider(c: BrushChannel, from: Float, get: (com.subspace.stickerlab.data.Bone) -> Float?, set: (com.subspace.stickerlab.data.Bone, Float) -> com.subspace.stickerlab.data.Bone) = RailSlider(
                channelShort(c), get(b) ?: limit ?: 1f, from..1f, channelColor(c), { v -> vm.editOneBone { set(it, v) } }, vm::commit, ::pct,
                channelPic(c), picked.filter { it.id != b.id }.mapNotNull(get),
            )
            listOfNotNull(
                slider(BrushChannel.STIFFNESS, 0f, { it.stiffness }) { x, v -> x.copy(stiffness = v) },
                slider(BrushChannel.SPRING, 0f, { it.spring }) { x, v -> x.copy(spring = v) },
                slider(BrushChannel.STRETCH, 0f, { it.stretch }) { x, v -> x.copy(stretch = v, squish = x.squishNow) },
                slider(BrushChannel.SQUISH, 0f, { it.squishNow }) { x, v -> x.copy(squish = v) },
                // (only when all of them have a limit of their own)
                if (limit != null && picked.all { it.limit != null }) slider(BrushChannel.LIMIT, 0.05f, { it.limit }) { x, v -> x.copy(limit = v) } else null,
            )
        }
        BoneMode.ANIMATE -> {
            val b = boneSystem.bone(tool.selectedBone) ?: return emptyList()
            val idx by vm.index.collectAsStateWithLifecycle()
            val tree = boneSystem.tree()
            val i = tree.indexOfFirst { it.bone.id == b.id }
            if (i < 0) return emptyList()
            val t = vm.playTime(idx)
            listOf(
                RailSlider("Turn", boneSystem.anim.angles(tree, t)[i], -180f..180f, accent, { v -> vm.animSetHere(b.id, angle = v) }, vm::commit, { v -> "%.0f°".format(v) }, SliderPic.TURN),
                RailSlider("Stretch", boneSystem.anim.stretches(tree, t)[i], com.subspace.stickerlab.anim.BoneDrag.MIN_STRETCH..com.subspace.stickerlab.anim.BoneDrag.MAX_STRETCH, Color(0xFF00C853), { v -> vm.animSetHere(b.id, stretch = v) }, vm::commit, ::pct, SliderPic.STRETCH),
            )
        }
        BoneMode.PARTS -> (boneSystem.parts.firstOrNull { it.id == tool.part } ?: tool.nextPart).let { at ->
            val rest = boneSystem.parts.filter { it.id in tool.parts && it.id != at.id }
            fun slider(label: String, pic: SliderPic, get: (com.subspace.stickerlab.data.StiffPart) -> Float, range: ClosedFloatingPointRange<Float>, color: Color, text: (Float) -> String, set: (com.subspace.stickerlab.data.StiffPart, Float) -> com.subspace.stickerlab.data.StiffPart) =
                RailSlider(label, get(at), range, color, { n -> vm.bonePart { p -> set(p, n) } }, vm::commit, text, pic, rest.map(get))
            val shift = { v: Float -> "%+.2f".format(v) }
            if (tool.areaMotion) listOfNotNull(
                slider("Floppy", SliderPic.FLOPPY, { it.floppy }, 0f..2f, accent, { "%.2f".format(it) }) { p, v -> p.copy(floppy = v) },
                slider("Stiff", SliderPic.STIFF, { it.stiff }, -0.5f..0.5f, channelColor(BrushChannel.STIFFNESS), shift) { p, v -> p.copy(stiff = v) },
                slider("Spring", SliderPic.SPRING, { it.spring }, -0.5f..0.5f, channelColor(BrushChannel.SPRING), shift) { p, v -> p.copy(spring = v) },
                slider("Limit", SliderPic.LIMIT, { it.turn }, 0.05f..1f, channelColor(BrushChannel.LIMIT), ::pct) { p, v -> p.copy(turn = v) },
                if (grid) slider("Hold", SliderPic.NET, { it.hold }, -0.5f..0.5f, NET_BLUE, shift) { p, v -> p.copy(hold = v) } else null,
            ) else listOfNotNull(
                slider("Rigid", SliderPic.RIGID, { it.amount }, 0f..1f, channelColor(BrushChannel.STIFFNESS), ::pct) { p, v -> p.copy(amount = v) },
                slider("Blend", SliderPic.BLEND, { it.blend }, 0f..1f, accent, ::pct) { p, v -> p.copy(blend = v) },
                slider("Skin", SliderPic.SKIN, { it.skin }, 0f..1f, SKIN_PINK, ::pct) { p, v -> p.copy(skin = v) },
                // (painted weights have no Smooth skin)
                if (boneSystem.weightsOn) null else slider("Smooth", SliderPic.SMOOTH, { it.smooth ?: bendSmooth }, 0f..1f, channelColor(BrushChannel.STRETCH), ::pct) { p, v -> p.copy(smooth = v) },
            )
        }
        BoneMode.GRID -> if (bend == null || !grid) emptyList() else {
            fun slider(label: String, key: String, pic: SliderPic, color: Color) =
                RailSlider(label, bend.p(key), 0f..1f, color, { v -> vm.setGrid(tool.elementId, key, v, live = true) }, vm::commit, ::pct, pic)
            listOf(
                slider("Hold", "gridHold", SliderPic.NET, NET_BLUE),
                slider("Skin", "gridSkin", SliderPic.SKIN, SKIN_PINK),
                slider("Squish", "gridSquish", SliderPic.SQUISH, channelColor(BrushChannel.SQUISH)),
                slider("Bounce", "gridBounce", SliderPic.SPRING, channelColor(BrushChannel.SPRING)),
                slider("Pull", "gridPull", SliderPic.FLOPPY, accent),
            )
        }
        else -> emptyList()
    }
}

private val NET_BLUE = Color(0xFF29B6F6)
private val SKIN_PINK = Color(0xFFFF80AB)

/** Short name of a bone value, for the upright sliders. */
private fun channelShort(c: BrushChannel) = when (c) {
    BrushChannel.STIFFNESS -> "Stiff"
    BrushChannel.SPRING -> "Spring"
    BrushChannel.STRETCH -> "Stretch"
    BrushChannel.SQUISH -> "Squish"
    BrushChannel.LIMIT -> "Limit"
}

/** What a bone value does, for its slider. */
private fun channelPic(c: BrushChannel) = when (c) {
    BrushChannel.STIFFNESS -> SliderPic.STIFF
    BrushChannel.SPRING -> SliderPic.SPRING
    BrushChannel.STRETCH -> SliderPic.STRETCH
    BrushChannel.SQUISH -> SliderPic.SQUISH
    BrushChannel.LIMIT -> SliderPic.LIMIT
}

/** The color of a bone value (its slider, its brush target). */
private fun channelColor(c: BrushChannel) = when (c) {
    BrushChannel.STIFFNESS -> PLUS_GREEN
    BrushChannel.SPRING -> PLUS_YELLOW
    BrushChannel.STRETCH -> Color(0xFF00C853)
    BrushChannel.SQUISH -> Color(0xFFFF1744)
    BrushChannel.LIMIT -> Color(0xFF26C6DA)
}

/** A mode switch: rounded, icon over a small label; filled while picked. */
@Composable
private fun ModeButton(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
    Column(
        Modifier.width(42.dp).height(44.dp).clip(RoundedCornerShape(14.dp)).background(bg).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, label, Modifier.size(18.dp), tint = fg)
        Text(label, fontSize = 8.sp, lineHeight = 9.sp, color = fg, maxLines = 1)
    }
}

/**
 * A choice in the rail (full width, rounded). [onPress] = picked as soon as it is touched instead
 * of on release; [onLongClick] = holding it does that instead of the tap (with a buzz).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RailChoice(
    label: String, icon: ImageVector?, selected: Boolean, onPress: Boolean = false,
    color: Color? = null, holdMark: Boolean = true, onLongClick: (() -> Unit)? = null, modifier: Modifier = Modifier,
    /** What it does, when [label] does not say it. */
    says: String? = null, onClick: () -> Unit,
) {
    // [color]: picked = filled with it, else a light tint of it
    val bg = when {
        color != null -> if (selected) color else color.copy(alpha = 0.2f)
        selected -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        color != null && selected -> if (color.luminance() > 0.45f) Color.Black else Color.White
        selected -> MaterialTheme.colorScheme.onSecondary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val click by rememberUpdatedState(onClick)
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val touch = when {
        onLongClick != null -> Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); onLongClick() },
        )
        onPress -> Modifier.pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false); click() } }
        else -> Modifier.clickable(onClick = onClick)
    }
    Row(
        modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(15.dp)).background(bg).then(touch)
            .holdHint(onLongClick != null && holdMark, inset = 5.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, says, Modifier.size(14.dp), tint = fg); Spacer(Modifier.width(4.dp)) }
        Text(label, fontSize = 10.sp, color = fg, maxLines = 1)
    }
}

/** Two or more small choices side by side (rows of two). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpRow(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(3.dp), maxItemsInEachRow = 2) {
        labels.forEachIndexed { i, l ->
            val sel = i == selected
            Box(
                Modifier.weight(1f).height(28.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (sel) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(l, fontSize = 10.sp, color = if (sel) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/** + (green, or yellow for springiness) and − (red): more or less with each stroke. */
@Composable
private fun PlusMinus(more: Boolean, plus: Color, onChange: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RoundSign("+", more, plus) { onChange(true) }
        RoundSign("−", !more, MINUS_RED) { onChange(false) }
    }
}

/** A round sign button: filled in its color while picked, outlined otherwise. */
@Composable
private fun RoundSign(sign: String, selected: Boolean, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(38.dp).clip(CircleShape).background(if (selected) color else color.copy(alpha = 0.12f))
            .border(2.dp, color, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(sign, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = if (selected) Color.White else color)
    }
}

/** Bones mode: + (drag a joint out, or tap) and − (drop a joint on it, or tap: the selected joint goes); unlink. */
@Composable
private fun BonesTools(
    tool: BoneTool, trashHot: Boolean, vm: EditorViewModel,
    onJointDrag: (Offset?) -> Unit, onJointDrop: (Offset) -> Unit, onJointTap: () -> Unit, onTrashRect: (Rect) -> Unit,
) {
    val drag by rememberUpdatedState(onJointDrag)
    val drop by rememberUpdatedState(onJointDrop)
    val tap by rememberUpdatedState(onJointTap)
    var boxPos by remember { mutableStateOf(Offset.Zero) }
    var pos by remember { mutableStateOf(Offset.Zero) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(PLUS_GREEN)
                .onGloballyPositioned { boxPos = it.positionInRoot() }
                .pointerInput(Unit) {
                    // drag a new joint out onto the preview; a tap puts one in the middle
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        var moved = false
                        pos = boxPos + down.position
                        while (true) {
                            val e = awaitPointerEvent()
                            val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            val d = ch.position - ch.previousPosition
                            if (d != Offset.Zero) {
                                if (!moved && (ch.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                                pos += d
                                if (moved) drag(pos)
                            }
                            ch.consume()
                        }
                        if (moved) { drop(pos); drag(null) } else tap()
                    }
                },
            contentAlignment = Alignment.Center,
        ) { Text("+", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White) }
        Box(
            Modifier.size(38.dp).clip(CircleShape)
                .background(if (trashHot) MINUS_RED else MINUS_RED.copy(alpha = if (tool.selectedJoint != null) 0.85f else 0.35f))
                .border(if (trashHot) 3.dp else 0.dp, Color.White, CircleShape)
                .onGloballyPositioned { onTrashRect(it.boundsInRoot()) }
                .clickable(enabled = tool.selectedJoint != null) { vm.deleteJoint() },
            contentAlignment = Alignment.Center,
        ) { Text("−", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White) }
    }
    Text("Joint", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    RailChoice("Unlink", Icons.Filled.LinkOff, false) { vm.unlinkJoint() }
}

/** The bones let go of what they only reach across a transparent gap (automatic weights). */
@Composable
private fun GapsChoice(el: Element, vm: EditorViewModel) {
    val bend = el.mods.firstOrNull { it.type == com.subspace.stickerlab.data.EffectType.BEND } ?: return
    if (el.boneSystem.weightsOn) return
    val on = bend.p("gaps") > 0.5f
    RailChoice("Cut at gaps", Icons.Filled.ContentCut, on) { vm.setBoneGaps(el.id, !on) }
}

/** Lasso mode: what a line does (new area / add / remove), then the areas in their colors; the picked one's stiffness is the slider below. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PartTools(tool: BoneTool, el: Element, vm: EditorViewModel) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(scheme.surfaceVariant)) {
        AreaDraw.entries.forEach { d ->
            val on = tool.areaDraw == d
            val fg = if (on) scheme.onSecondary else scheme.onSurfaceVariant
            Column(
                Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(10.dp)).background(if (on) scheme.secondary else Color.Transparent)
                    .clickable { vm.setBoneTool { it.copy(areaDraw = d) } },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    when (d) { AreaDraw.NEW -> Icons.Filled.Gesture; AreaDraw.ADD -> Icons.Filled.Add; AreaDraw.REMOVE -> Icons.Filled.Remove },
                    null, Modifier.size(16.dp), tint = fg,
                )
                Text(d.label, fontSize = 7.sp, lineHeight = 9.sp, maxLines = 1, color = fg)
            }
        }
    }
    // which sliders are below: the area's shape and hold, or how it moves
    val at = el.boneSystem.parts.firstOrNull { it.id == tool.part }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        listOf("Area" to false, "Motion" to true).forEach { (label, motion) ->
            val on = tool.areaMotion == motion
            Box(
                Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(8.dp)).background(if (on) scheme.primary else scheme.surfaceVariant)
                    .clickable { vm.setBoneTool { it.copy(areaMotion = motion) } },
                contentAlignment = Alignment.Center,
            ) { Text(label, fontSize = 9.sp, maxLines = 1, color = if (on) scheme.onPrimary else scheme.onSurfaceVariant) }
        }
    }
    if (tool.areaMotion && (at ?: tool.nextPart).let { it.moves || it.hold != 0f }) RailChoice("Reset", null, false) { vm.bonePart(live = false) { it.still() } }
    GapsChoice(el, vm)
    if (tool.multi && el.boneSystem.parts.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        val all = tool.parts.size == el.boneSystem.parts.size
        RailChoice(if (all) "None" else "All", null, false, modifier = Modifier.weight(1f)) {
            vm.setBoneTool { it.copy(pickedParts = if (all) emptySet() else el.boneSystem.parts.map { p -> p.id }.toSet()) }
        }
        if (tool.parts.isNotEmpty()) RailChoice("${tool.parts.size}", Icons.Filled.Delete, false, says = "Delete ${tool.parts.size} areas", modifier = Modifier.weight(1f)) { vm.deleteBoneParts(tool.parts) }
    }
    Text(if (el.boneSystem.parts.isEmpty()) "No areas yet" else "Areas", fontSize = 9.sp, color = scheme.onSurfaceVariant)
    el.boneSystem.parts.forEach { p ->
        val on = p.id in tool.parts
        val color = Color(p.color)
        Row(
            Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(8.dp)).background(if (on) color.copy(alpha = 0.3f) else Color.Transparent)
                .border(if (on) 2.5.dp else 1.5.dp, color, RoundedCornerShape(8.dp))
                // tap: this one (or not any more); hold: several
                .combinedClickable(
                    onClick = { vm.setBoneTool { if (it.multi) it.tapPart(p.id) else it.copy(selectedPart = if (on) null else p.id) } },
                    onLongClick = { vm.setBoneTool { t -> t.startMulti().let { it.copy(pickedParts = it.pickedParts + p.id) } } },
                ).padding(start = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Area ${p.slot + 1}", Modifier.weight(1f), fontSize = 10.sp, maxLines = 1, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
            Box(Modifier.fillMaxHeight().width(26.dp).clickable { vm.deleteBonePart(p.id) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Delete, "Delete area ${p.slot + 1}", Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
            }
        }
    }
}

/** Grid mode: the net on or off, how fine it is; what it does is on the sliders below. */
@Composable
private fun GridTools(el: Element, vm: EditorViewModel) {
    val bend = el.mods.firstOrNull { it.type == com.subspace.stickerlab.data.EffectType.BEND } ?: return
    val on = com.subspace.stickerlab.anim.GridPhysics.on(bend)
    RailChoice(if (on) "Grid on" else "Grid off", Icons.Filled.Grid4x4, on, says = "Grid physics") { vm.setGrid(el.id, "physics", if (on) 0f else 1f) }
    if (!on) return
    Text("Points", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    listOf("Coarse", "Medium", "Fine").forEachIndexed { i, label -> RailChoice(label, null, bend.i("gridRes") == i) { vm.setGrid(el.id, "gridRes", i.toFloat()) } }
    GapsChoice(el, vm)
}

/** Cuts mode: how the next one is drawn, then the cuts in the picture. */
@Composable
private fun CutTools(tool: BoneTool, el: Element, vm: EditorViewModel) {
    val scheme = MaterialTheme.colorScheme
    OpRow(listOf("Free", "Straight"), if (tool.straightCut) 1 else 0) { i -> vm.setBoneTool { it.copy(straightCut = i == 1) } }
    GapsChoice(el, vm)
    val cuts = el.boneSystem.cuts
    Text(if (cuts.isEmpty()) "No cuts yet" else "Cuts", fontSize = 9.sp, color = scheme.onSurfaceVariant)
    cuts.forEachIndexed { i, c ->
        val on = c.id == tool.selectedCut
        Row(
            Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(8.dp)).background(if (on) scheme.primary.copy(alpha = 0.3f) else scheme.surfaceVariant)
                .clickable { vm.setBoneTool { it.copy(selectedCut = if (on) null else c.id) } }.padding(start = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Cut ${i + 1}", Modifier.weight(1f), fontSize = 10.sp, maxLines = 1, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
            Box(Modifier.fillMaxHeight().width(26.dp).clickable { vm.deleteBoneCut(c.id) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Delete, "Delete cut ${i + 1}", Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
            }
        }
    }
    if (cuts.size > 1) RailChoice("Delete all", Icons.Filled.Delete, false) { vm.deleteBoneCut(null) }
}

/** Several are being picked: all of them, or none. */
@Composable
private fun PickAll(all: Boolean, onPick: (Boolean) -> Unit) = RailChoice(if (all) "Pick none" else "Pick all", null, false) { onPick(!all) }

/** Tune mode: the picked bones (their sliders are below), cut them, limits of their own. */
@Composable
private fun WireTools(tool: BoneTool, boneSystem: BoneSystem, limit: Float?, vm: EditorViewModel) {
    if (tool.multi) PickAll(boneSystem.bones.isNotEmpty() && tool.bones.size == boneSystem.bones.size) { all -> vm.setBoneTool { it.copy(pickedBones = if (all) boneSystem.bones.map { b -> b.id }.toSet() else emptySet()) } }
    val b = boneSystem.bone(tool.bone)
    if (b == null) { Text(if (tool.multi) "Tap bones" else "Tap a bone", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center); return }
    val picked = boneSystem.bones.filter { it.id in tool.bones }
    Text(if (picked.size > 1) "${picked.size} bones" else boneSystem.nameOf(b), fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 2, textAlign = TextAlign.Center)
    RailChoice(if (picked.size > 1) "Cut ${picked.size}" else "Cut", Icons.Filled.ContentCut, false) { vm.deleteBone() }
    val free = picked.all { it.weightless }
    RailChoice("Weightless", null, free, says = if (free) "Weightless: only joins other bones" else "Make it only join other bones, without carrying the picture") {
        vm.setWeightless(tool.elementId, tool.bones, !free)
    }
    if (limit != null) {
        val own = picked.all { it.limit != null }
        RailChoice(if (own) "Own limit" else "Effect limit", null, own) {
            vm.editOneBone(live = false) { it.copy(limit = if (own) null else it.limit ?: limit) }
        }
    }
}

/** Animate mode: record, how a grabbed bone moves, rest pose; the bone picked. */
@Composable
private fun AnimateTools(tool: BoneTool, boneSystem: BoneSystem, vm: EditorViewModel) {
    RailChoice("Record", Icons.Filled.FiberManualRecord, tool.record, color = RECORD_RED) { vm.setRecording(!tool.record) }
    Text("Move", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    com.subspace.stickerlab.anim.BoneMove.entries.forEach { m ->
        RailChoice(m.label, null, tool.moveTool == m, onPress = true) { vm.setBoneMove(m) }
    }
    Text(
        when (tool.moveTool) {
            com.subspace.stickerlab.anim.BoneMove.LOCKED -> "Keeps its length: the tip circles its root."
            com.subspace.stickerlab.anim.BoneMove.FREE -> "The tip follows the finger: turns and stretches."
            com.subspace.stickerlab.anim.BoneMove.SPREAD -> "Its parents turn with it, in equal shares."
        },
        fontSize = 8.sp, lineHeight = 9.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    RailChoice("Rest pose", Icons.Filled.Replay, false) { vm.animRestPose() }
    val b = boneSystem.bone(tool.selectedBone)
    Text(b?.let { boneSystem.nameOf(it) } ?: "Tap a bone", fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 2, textAlign = TextAlign.Center)
}

/** Paint with the finger, or draw a line around what is meant. */
@Composable
private fun BrushOrLasso(tool: BoneTool, vm: EditorViewModel) =
    OpRow(listOf("Brush", "Lasso"), if (tool.lasso) 1 else 0) { i -> vm.setBoneTool { it.copy(lasso = i == 1) } }

/** Weight mode: on / off, the brush (Add / Set / Blur / Smear, + / −) and the bone painted. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeightTools(tool: BoneTool, el: Element, vm: EditorViewModel) {
    val boneSystem = el.boneSystem
    if (!boneSystem.weightsOn) {
        Text("Painted weights are an alternative to the automatic blend.", fontSize = 9.sp, lineHeight = 11.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        RailChoice("Turn on", null, true) { vm.setWeightsOn(el.id, true) }
        return
    }
    // on top: bones added after the weights were made have none (they don't move the picture yet)
    val unweighted = androidx.compose.runtime.remember(boneSystem.weights, boneSystem.bones) {
        boneSystem.weights?.let { com.subspace.stickerlab.anim.Weights.unweighted(it, boneSystem) }.orEmpty()
    }
    if (unweighted.isNotEmpty()) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFFFFA000).copy(alpha = 0.22f))
                .border(1.dp, Color(0xFFFFA000), RoundedCornerShape(10.dp)).padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, null, Modifier.size(14.dp), tint = Color(0xFFFFA000))
                Spacer(Modifier.width(3.dp))
                Text(
                    if (unweighted.size == 1) "1 bone has no weight" else "${unweighted.size} bones have no weight",
                    fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Medium,
                )
            }
            Text("New bones don't move the picture yet.", fontSize = 9.sp, lineHeight = 11.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            RailChoice("Weigh new", null, true, color = Color(0xFFFFA000)) { vm.weighNewBones(el.id) }
        }
    }
    BrushOrLasso(tool, vm)
    if (tool.lasso) com.subspace.stickerlab.anim.LassoOp.entries.forEach { o ->
        RailChoice(o.label, null, tool.lassoOp == o) { vm.setBoneTool { it.copy(lassoOp = o) } }
    }
    else OpRow(WeightOp.entries.map { it.label }, tool.weightOp.ordinal) { i -> vm.setBoneTool { it.copy(weightOp = WeightOp.entries[i]) } }
    if (!tool.lasso) Row(
        Modifier.fillMaxWidth().height(32.dp).clip(RoundedCornerShape(16.dp))
            .background(if (tool.falloffOpen) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable { vm.setBoneTool { it.copy(falloffOpen = !it.falloffOpen) } },
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (tool.falloffOpen) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant
        FalloffIcon(tool.falloff, Modifier.size(26.dp, 14.dp), ink)
        Text("Falloff", Modifier.padding(start = 5.dp), fontSize = 10.sp, maxLines = 1, color = ink)
    }
    if (!tool.lasso && tool.weightOp == WeightOp.ADD) PlusMinus(tool.more, PLUS_GREEN) { v -> vm.setBoneTool { it.copy(more = v) } }
    RailChoice("Stop at alpha", null, tool.visibleOnly) { vm.setBoneTool { it.copy(visibleOnly = !it.visibleOnly) } }
    RailChoice("Bone colors", null, tool.boneColors) { vm.setBoneTool { it.copy(boneColors = !it.boneColors) } }
    RailChoice("Cut at gaps", Icons.Filled.ContentCut, false) { vm.cutWeightsAtGaps() }
    // the bone painted: the body first, then every bone in its color
    val picked = boneSystem.carrier(tool.weightBone)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        (listOf("") + boneSystem.bones.map { it.id }).forEachIndexed { i, id ->
            if (boneSystem.bone(id)?.weightless == true) return@forEachIndexed
            val sel = id == picked
            Box(
                Modifier.size(24.dp).clip(CircleShape).background(Color(boneSystem.colorOf(id)))
                    .border(if (sel) 3.dp else 1.dp, if (sel) MaterialTheme.colorScheme.onSurface else Color.Black.copy(alpha = 0.3f), CircleShape)
                    .clickable { vm.setBoneTool { it.copy(weightBone = id, selectedBone = id.ifEmpty { null }) } },
                contentAlignment = Alignment.Center,
            ) { Text(if (id.isEmpty()) "B" else "$i", fontSize = 9.sp, color = Color.Black.copy(alpha = 0.75f)) }
        }
    }
    Text(
        boneSystem.bone(picked)?.let { boneSystem.nameOf(it) } ?: "Body (stays)", fontSize = 10.sp, maxLines = 1,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    RailChoice("Reset", null, false) { vm.setWeightsOn(el.id, true, reset = true) }
    RailChoice("Off", null, false) { vm.setWeightsOn(el.id, false) }
}

/**
 * An upright slider: fills from the bottom; touch and drag anywhere on it to set the value.
 * [label] on top, the value below.
 */
@Composable
fun VerticalSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    color: Color,
    onChange: (Float) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    /** What it does, shown inside it ([sliderInside]); null = plain. [others] = values marked beside its own. */
    pic: SliderPic? = null, others: List<Float> = emptyList(),
    valueText: (Float) -> String = { "%.2f".format(it) },
) {
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
    val r by rememberUpdatedState(range)
    val frac = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 9.sp, maxLines = 1, softWrap = false, letterSpacing = (-0.2).sp, overflow = androidx.compose.ui.text.style.TextOverflow.Visible, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            Modifier.weight(1f).then(if (pic == null) Modifier.width(22.dp) else Modifier.fillMaxWidth().widthIn(max = 34.dp)).padding(vertical = 2.dp).clip(RoundedCornerShape(if (pic == null) 11.dp else 8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .then(if (pic == null) Modifier else Modifier.border(1.dp, androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.outlineVariant, color, 0.5f), RoundedCornerShape(8.dp)))
                .pointerInput(Unit) {
                    fun set(y: Float) {
                        val f = (1f - y / size.height).coerceIn(0f, 1f)
                        change(r.start + (r.endInclusive - r.start) * f)
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        set(down.position.y)
                        while (true) {
                            val e = awaitPointerEvent()
                            val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            set(ch.position.y)
                            ch.consume()
                        }
                        done()
                    }
                },
        ) {
            if (pic == null) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(frac).background(color.copy(alpha = 0.85f)))
            else {
                val dim = MaterialTheme.colorScheme.surface; val mark = MaterialTheme.colorScheme.onSurface
                fun part(v: Float) = ((v - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    sliderInside(pic, frac, if (range.start < 0f) part(0f) else 0f, color, others.map(::part), dim, mark)
                }
            }
        }
        Text(valueText(value), fontSize = 9.sp, maxLines = 1)
    }
}
