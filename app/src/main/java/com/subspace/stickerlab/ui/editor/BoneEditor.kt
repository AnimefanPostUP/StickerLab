package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.ui.layout.onSizeChanged
import com.subspace.stickerlab.ui.common.Touch
import com.subspace.stickerlab.ui.common.restFirst
import com.subspace.stickerlab.ui.common.toggleMark
import com.subspace.stickerlab.ui.common.boxGround
import com.subspace.stickerlab.ui.common.BOX_SHAPE
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.draw.drawBehind
import com.subspace.stickerlab.ui.common.holdHint
import com.subspace.stickerlab.data.squishNow
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Grid4x4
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.Undo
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
import androidx.compose.ui.draw.alpha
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
import com.subspace.stickerlab.ui.common.navTab
import com.subspace.stickerlab.data.MotionSpecs
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.ui.common.AppIcons
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.EditorSquare
import com.subspace.stickerlab.ui.common.HoverPanel
import kotlin.math.roundToInt

/** The test animations of the split view ("own" = the element's own motion). */
private val TEST_MOTIONS = listOf("own", "bounce", "shake", "wobble", "hover", "swing", "jelly", "squeeze", "spin", "dash", "punch", "figure8")

private fun testLabel(n: String) = if (n == "own") "Own motion" else MotionSpecs.spec(n)?.label ?: n.replaceFirstChar { it.uppercase() }

/** Green = more, red = less; on springiness yellow = more. */
private val PLUS_GREEN = Color(0xFF2E7D32)
private val PLUS_YELLOW = Color(0xFFF9A825)
private val MINUS_RED = Color(0xFFC62828)

/**
 * The Bone Editor: the element with the bones on its own (the scene optional), still. The tools are in a row at the top, in the split
 * view between its halves, in landscape in a column at the left, a color per group ([BoneToolBar]); what the picked one can be set to sits in a narrow rail at the right (its options, then its sliders, upright);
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
    // how much of it is the test animation's; while the line between them is dragged only here
    var splitAt by remember(prefs.boneSplitAt) { mutableStateOf(prefs.boneSplitAt) }
    var splitSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    Box(modifier.fillMaxSize().onGloballyPositioned { rootPos = it.positionInRoot() }) {
        Row(Modifier.fillMaxSize()) {
            // (lying, where height is short: a column at the left, all the height for the views)
            if (landscape) BoneToolBar(tool, vm)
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
            Column(Modifier.weight(1f).fillMaxHeight()) {
                val animating = tool.mode == BoneMode.ANIMATE
                val split = prefs.boneSplit && !animating
                // upright: a row over the view, in the split view between the two
                if (!landscape && !split) BoneToolBar(tool, vm, lying = true)
                val testPane: @Composable (Modifier) -> Unit = { m ->
                    Box(m) { TestView(vm, prefs, el, background, custom, matte, testView) { testView = it } }
                }
                val divider: @Composable () -> Unit = {
                    SplitLine(landscape, { d ->
                        val all = if (landscape) splitSize.width else splitSize.height
                        if (all > 0) splitAt = (splitAt + d / all).coerceIn(0.2f, 0.8f)
                    }) { vm.appPrefs.update { it.copy(boneSplitAt = splitAt) } }
                }
                Column(Modifier.weight(1f).fillMaxWidth().onSizeChanged { splitSize = it }) {
                if (split && !landscape) { testPane(Modifier.weight(splitAt).fillMaxWidth()); divider(); BoneToolBar(tool, vm, lying = true) }
                Row(Modifier.weight(if (split && !landscape) 1f - splitAt else 1f).fillMaxWidth()) {
                if (split && landscape) { testPane(Modifier.weight(splitAt).fillMaxHeight()); divider() }
                Box(Modifier.weight(if (split && landscape) 1f - splitAt else 1f).fillMaxHeight().onGloballyPositioned { editBounds = it.boundsInRoot() }) {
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
                        boneOpacity = prefs.boneEditorOpacity,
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
                    if (!animating) Box(Modifier.align(Alignment.BottomStart).padding(6.dp)) {
                        ViewButton(Icons.Filled.Splitscreen, if (split) "Hide the test animation" else "Split view: play it with a test animation", split, onClick = { vm.appPrefs.update { it.copy(boneSplit = !it.boneSplit) } })
                    }
                    ModeHint(tool, el.boneSystem, Modifier.align(Alignment.BottomStart).padding(start = if (animating) 8.dp else 56.dp, bottom = 8.dp, end = 72.dp))
                    if (!tool.locked && !animating) PhysicsKnob(vm, frameRoot.width, Modifier.align(Alignment.BottomEnd).padding(10.dp))
                    // recording: a red frame round the view
                    if (animating && tool.record) Box(Modifier.matchParentSize().border(3.dp, RECORD_RED))
                }
                }
                }
                if (animating) BoneTimeline(tool, el, ui.doc, vm)
            }
            rail()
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
    val text = if (tool.setsPoints(boneSystem.weightsOn)) "Tap to set points around it, drag one to move it. Tap the first (or Close) when done." else when (tool.mode.takeUnless { tool.multi && tool.picks }) {
        null -> if (tool.pickLasso && tool.mode != BoneMode.PARTS) "Draw a line around bones to pick them; a tap picks one or lets it go." else if (tool.mode == BoneMode.PARTS) "Tap areas to pick them or let them go. The sliders set all picked ones." else "Tap bones to pick them or let them go; hold one and drag along connected ones to pick them all."
        BoneMode.BONES -> "Tap empty room for a joint (joined to the selected one). Touch a joint and drag to nudge it (slower than the finger); onto − to delete it. Hold a bone to pick several."
        BoneMode.CUT -> if (tool.connect) "Drag from joint to joint (or tap one, then the other) for a new bone." else "Draw a line across bones to cut them, or tap one."
        BoneMode.BRUSH -> if (tool.lasso) "Draw a line around bones to change them all at once." else "Paint over the bones."
        BoneMode.WIRE -> if (tool.pickLasso) "Draw a line around bones to pick them." else if (tool.bone == null) "Tap a bone to edit it. Hold one to pick several, and drag on along connected ones." else "Set the bone's values on the side."
        BoneMode.WEIGHT -> if (!boneSystem.weightsOn) "Painted weights are off: switch them on at the side."
        else if (tool.lasso) when (tool.lassoOp) {
            com.subspace.stickerlab.anim.LassoOp.PIECE -> "Draw around a part to make it stiff: it moves as one piece with the bone that carries most of it."
            com.subspace.stickerlab.anim.LassoOp.BONE -> "Tap a bone to pick it, then draw around the part it should carry."
            com.subspace.stickerlab.anim.LassoOp.SOFT -> "Draw around a part to make it soft again."
        }
        else "Tap a bone to pick it, then paint where it carries the picture."
        BoneMode.PARTS -> when {
            (tool.areaDraw == AreaDraw.NEW && (tool.multi || tool.part == null)) || (tool.areaDraw == AreaDraw.ADD && tool.part == null) -> "Draw around a part that should be less soft. Tap an area to pick it, hold it to pick several."
            tool.areaDraw == AreaDraw.NEW && !tool.multi && tool.part != null -> "Drag the outline's points and the two handles of the picked one. Or draw around another part."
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
        Text(text, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 5, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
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
    CompactSlider(
        "Bones opacity in this editor", prefs.boneEditorOpacity, 0.1f..1f, 1f, { v -> vm.appPrefs.update { it.copy(boneEditorOpacity = v) } }, {},
        valueText = ::pct, track = com.subspace.stickerlab.ui.common.Tracks.Overlay,
    )
    CompactSlider(
        "Playback speed", prefs.boneSpeed, 0.25f..3f, 1f, { v -> vm.appPrefs.update { it.copy(boneSpeed = v) } }, {},
        valueText = { v -> "×%.2f".format(v) }, track = com.subspace.stickerlab.ui.common.LabTracks.Speed,
    )
    CompactSlider(
        "Frame count", prefs.boneFrames, 0.5f..4f, 1f, { v -> vm.appPrefs.update { it.copy(boneFrames = v) } }, {},
        valueText = { v -> "×%.2f (%d frames)".format(v, (doc.output.frames * v).roundToInt().coerceIn(4, 240)) }, track = com.subspace.stickerlab.ui.common.LabTracks.Layers,
    )
    CompactSlider(
        "Joint drag", prefs.boneJointSpeed, 0.1f..1f, 0.25f, { v -> vm.appPrefs.update { it.copy(boneJointSpeed = v) } }, {},
        valueText = { v -> "%.0f%% of the finger".format(v * 100) }, track = lying(SliderPic.SHARE),
    )
    Hint("Speed and frames only change the split view's test animation and the physics handle, not the export. Joint drag: a dragged joint moves by this share of your finger's way, for fine placing.")
}

// ---- the side rail ---------------------------------------------------------------------------

/** Width of the side rail: one column of tools and boxes. */
private val RAIL = 50.dp

/** The tools of the bar, by what they are for: the bones themselves, their values, the picture on them, physics. */
private val TOOL_GROUPS = listOf(
    Color(0xFFFFB300) to listOf(BoneMode.BONES, BoneMode.CUT),
    Color(0xFF66BB6A) to listOf(BoneMode.BRUSH, BoneMode.WIRE),
    Color(0xFFEC6BB0) to listOf(BoneMode.PARTS, BoneMode.SPLIT, BoneMode.WEIGHT),
    Color(0xFF29B6F6) to listOf(BoneMode.GRID),
)

/** The tools, one below the other, [lying] in a row (they scroll where there is no room); Animate, an editor of its own, first. */
@Composable
private fun BoneToolBar(tool: BoneTool, vm: EditorViewModel, lying: Boolean = false) {
    val ground = MaterialTheme.colorScheme.surfaceContainerLow
    val animate = @Composable { EditorSquare(BoneMode.ANIMATE.label, Icons.Filled.Animation, tool.mode == BoneMode.ANIMATE, if (lying) Modifier.size(42.dp) else Modifier) { vm.setBoneTool { it.copy(mode = BoneMode.ANIMATE) } } }
    fun frame(color: Color) = Modifier.clip(RoundedCornerShape(15.dp)).background(color.copy(alpha = 0.10f)).border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(15.dp)).padding(2.dp)
    val buttons = @Composable { color: Color, group: List<BoneMode>, wide: androidx.compose.ui.unit.Dp -> group.forEach { m -> ModeButton(modeIcon(m), m.label, tool.mode == m, color, if (lying) 38.dp else 44.dp, wide) { vm.setBoneTool { it.copy(mode = m) } } } }
    if (lying) androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().background(ground)) {
        // as wide as they fit beside each other (narrower than that they scroll)
        val n = TOOL_GROUPS.sumOf { it.second.size }; val gap = 2.dp; val between = 4.dp; val side = 4.dp
        val rest = side * 2 + 42.dp + between * TOOL_GROUPS.size + 4.dp * TOOL_GROUPS.size + gap * (n - TOOL_GROUPS.size)
        val wide = ((maxWidth - rest) / n).coerceIn(31.dp, 41.dp)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = side, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(between),
        ) {
            animate()
            TOOL_GROUPS.forEach { (color, group) -> Row(frame(color), horizontalArrangement = Arrangement.spacedBy(gap)) { buttons(color, group, wide) } }
        }
    } else Column(
        Modifier.width(48.dp).fillMaxHeight().background(ground).verticalScroll(rememberScrollState()).padding(horizontal = 1.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        animate()
        TOOL_GROUPS.forEach { (color, group) -> Column(frame(color), verticalArrangement = Arrangement.spacedBy(3.dp)) { buttons(color, group, 41.dp) } }
    }
}

/** The line between the test animation and the bones: dragged, it gives one of them more room ([beside]: they stand side by side). */
@Composable
private fun SplitLine(beside: Boolean, onDrag: (Float) -> Unit, onDone: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val drag by rememberUpdatedState(onDrag); val done by rememberUpdatedState(onDone)
    Box(
        (if (beside) Modifier.width(14.dp).fillMaxHeight() else Modifier.height(14.dp).fillMaxWidth()).background(c.surfaceContainer).semantics { contentDescription = "Size of the split view" }
            .pointerInput(beside) { detectDragGestures(onDragEnd = { done() }, onDragCancel = { done() }) { ch, d -> ch.consume(); drag(if (beside) d.x else d.y) } },
        contentAlignment = Alignment.Center,
    ) { Box((if (beside) Modifier.size(4.dp, 36.dp) else Modifier.size(36.dp, 4.dp)).clip(CircleShape).background(c.onSurfaceVariant.copy(alpha = 0.7f))) }
}

private fun modeIcon(m: BoneMode): ImageVector = when (m) {
    BoneMode.BONES -> Icons.Filled.AccountTree; BoneMode.CUT -> AppIcons.CutJoin
    BoneMode.BRUSH -> Icons.Filled.Brush; BoneMode.WIRE -> Icons.Filled.Cable
    BoneMode.WEIGHT -> Icons.Filled.Gradient; BoneMode.ANIMATE -> Icons.Filled.Animation
    BoneMode.PARTS -> Icons.Filled.Gesture; BoneMode.SPLIT -> Icons.Filled.ContentCut
    BoneMode.GRID -> Icons.Filled.Grid4x4
}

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
    val tools: @Composable (Modifier) -> Unit = { m -> androidx.compose.runtime.CompositionLocalProvider(LocalRailColor provides groupColor(tool.mode)) {
        // (the areas scroll on their own, what is above them stays)
        if (tool.mode == BoneMode.PARTS) Column(m.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PartTools(tool, el, vm)
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) { AreaList(tool, el, vm) }
        }
        // the mode's tools (scroll when they do not fit)
        else Column(
            m.fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            when (tool.mode) {
                BoneMode.BONES -> if (tool.multi) WireTools(tool, boneSystem, vm) else {
                    BonesTools(tool, trashHot, vm, onJointDrag, onJointDrop, onJointTap, onTrashRect)
                    val joint = tool.selectedJoint
                    val isMain = joint != null && boneSystem.rootOf(joint) == joint
                    RailChoice(
                        if (isMain) "Main" else "Set main",
                        Icons.Filled.GpsFixed,
                        isMain,
                        says = if (isMain) "The main joint of its bones" else "Make the picked joint the main one of its bones", mark = false,
                    ) { if (joint != null && !isMain) vm.setMainJoint(joint) }
                    RailGroup("Pull on the picture") {
                        RailChoice("Show pull", Icons.Filled.Gradient, tool.showPull) { onTool { it.copy(showPull = !it.showPull) } }
                        GapsChoice(el, vm)
                    }
                }
                BoneMode.PARTS -> {}
                BoneMode.SPLIT -> CutTools(tool, el, vm)
                BoneMode.GRID -> GridTools(el, vm)
                BoneMode.CUT -> RailGroup("Draw a line to") {
                    OpRow(listOf("Cut", "Connect"), if (tool.connect) 1 else 0, icons = listOf(Icons.Filled.ContentCut, Icons.Filled.Link)) { i -> onTool { it.copy(connect = i == 1) } }
                }
                BoneMode.BRUSH -> {
                    RailGroup("Paint with") { BrushOrLasso(tool, vm) }
                    // (which values are painted: the buttons at their sliders)
                    val painted = tool.brushChannels(limit != null)
                    RailGroup("Change values") {
                    OpRow(BrushOp.entries.map { it.label }, tool.op.ordinal) { i -> onTool { it.copy(op = BrushOp.entries[i]) } }
                    if (tool.op == BrushOp.RELATIVE) PlusMinus(tool.more, if (painted == listOf(BrushChannel.SPRING)) PLUS_YELLOW else PLUS_GREEN) { v -> onTool { it.copy(more = v) } }
                    }
                }
                BoneMode.WIRE -> WireTools(tool, boneSystem, vm)
                BoneMode.WEIGHT -> WeightTools(tool, el, vm)
                BoneMode.ANIMATE -> AnimateTools(tool, boneSystem, vm)
            }
        }
    } }
    // the mode's sliders, upright, one below the other; the on / off buttons lie between them
    val list = sliderSet(tool, boneSystem, limit, vm, onSizePreview, el.mods.firstOrNull { it.type == com.subspace.stickerlab.data.EffectType.BEND })
    val sliders: @Composable (Modifier) -> Unit = { m ->
        val own = list.count { !it.ofGrid }
        Column(m.fillMaxWidth().padding(top = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            // what they set (and what the names mean); an area has two sets of them
            if (tool.mode == BoneMode.PARTS) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(9.dp))) {
                val c = MaterialTheme.colorScheme
                val tabs = if (com.subspace.stickerlab.anim.GridPhysics.on(el.mods.firstOrNull { it.type == com.subspace.stickerlab.data.EffectType.BEND })) listOf("Shape", "Bone", "Grid") else listOf("Shape", "Bone")
                tabs.forEachIndexed { i, label ->
                    val on = tool.areaTab.coerceAtMost(tabs.lastIndex) == i
                    Box(
                        Modifier.fillMaxWidth().height(24.dp).background(if (on) c.primary.copy(alpha = 0.18f) else c.surfaceContainerLow).toggleMark(on).clickable { vm.setBoneTool { it.copy(areaTab = i) } },
                        contentAlignment = Alignment.Center,
                    ) { Text(label, fontSize = 10.sp, maxLines = 1, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) c.primary else c.onSurfaceVariant) }
                }
            } else Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(
                when (if (tool.picksBones) BoneMode.WIRE else tool.mode) {
                    BoneMode.BRUSH, BoneMode.WEIGHT -> "Brush settings"
                    BoneMode.GRID -> "All bones"; BoneMode.WIRE -> "Bone settings"; else -> "Settings"
                },
                fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Medium, maxLines = 2, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface,
            )
            if (tool.mode == BoneMode.GRID || list.any { it.ofGrid }) com.subspace.stickerlab.ui.common.InfoButton(NET_INFO, size = 22.dp) }
            list.forEachIndexed { i, sp ->
                if (i == own) Text("Net, this bone", fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Medium, maxLines = 2, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
                RailBox(
                    sp,
                    { v -> if (sp.shows != null) vm.setBoneTool { it.copy(netPart = sp.shows) }; sp.onChange(v) },
                    { sp.onDone(); if (sp.shows != null) vm.setBoneTool { it.copy(netPart = null) } },
                    Modifier.fillMaxWidth(),
                )
            }
        }
    }
    val rail = Modifier.fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(horizontal = 3.dp, vertical = 6.dp)
    // the options on top; in landscape, where height is short, beside the sliders
    if (LocalLandscape.current && list.isNotEmpty()) Row(Modifier.width(RAIL * 2).then(rail), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        tools(Modifier.weight(1f).fillMaxHeight())
        sliders(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()))
    } else androidx.compose.foundation.layout.BoxWithConstraints(Modifier.width(RAIL).then(rail)) {
        // the sliders as high as they are, the options above them get the rest (where that is little, the sliders scroll)
        val most = maxHeight * 0.62f
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            tools(Modifier.weight(1f))
            if (list.isNotEmpty()) sliders(Modifier.heightIn(max = most).verticalScroll(rememberScrollState()))
        }
    }
}

/** How far a finger goes up or down for the whole range of a [RailBox]. */
private val RAIL_RUN = 200.dp

/**
 * A slider of the rail as a box: slid up and down from where it is (touching it changes nothing yet). Its name below it turns it
 * on and off, where it can be.
 */
@Composable
private fun RailBox(s: RailSlider, onChange: (Float) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val off = s.on == false
    val tint = if (off) c.outline else s.color
    val change by rememberUpdatedState(onChange); val done by rememberUpdatedState(onDone); val now by rememberUpdatedState(s)
    val span = s.range.endInclusive - s.range.start
    fun part(v: Float) = ((v - s.range.start) / span).coerceIn(0f, 1f)
    Column(modifier.alpha(if (!s.enabled) 0.3f else if (off || s.idle) 0.82f else 1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().height(44.dp).clip(BOX_SHAPE).background(boxGround(tint))
                .semantics {
                    contentDescription = "${s.label}, slider"; stateDescription = s.text(s.value)
                    progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(s.value.coerceIn(s.range), s.range)
                    if (s.enabled) setProgress { v -> change(v.coerceIn(now.range)); done(); true }
                }
                .pointerInput(s.enabled) {
                    if (!s.enabled) return@pointerInput
                    awaitEachGesture {
                        // (what moves at once scrolls the rail)
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (restFirst(down) != Touch.DRAG) return@awaitEachGesture
                        val from = now.value; var moved = false
                        while (true) {
                            val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            val way = down.position.y - ch.position.y
                            if (!ch.pressed) break
                            ch.consume()
                            if (!moved && kotlin.math.abs(way) < 3.dp.toPx()) continue
                            moved = true
                            change((from + way / RAIL_RUN.toPx() * (now.range.endInclusive - now.range.start)).coerceIn(now.range))
                        }
                        if (moved) done()
                    }
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            val dim = c.surface; val mark = c.onSurface
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) { sliderInside(s.pic, part(s.value), if (s.range.start < 0f) part(0f) else 0f, tint, s.others.map(::part), dim, mark) }
            Text(
                s.text(s.value), Modifier.padding(bottom = 2.dp).clip(RoundedCornerShape(5.dp)).background(c.surface.copy(alpha = 0.62f)).padding(horizontal = 3.dp),
                fontSize = 9.5.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold, color = c.onSurface,
            )
        }
        val on = s.on; val shape = RoundedCornerShape(6.dp)
        Box(
            Modifier.padding(top = 2.dp).fillMaxWidth().height(20.dp).clip(shape).then(
                if (on == null) Modifier
                else Modifier.background(if (on) s.color.copy(alpha = 0.34f) else c.surfaceVariant).toggleMark(on)
                    .clickable(enabled = s.enabled, onClickLabel = "${s.label} ${if (on) "off" else "on"}", onClick = s.onToggle)
                    .semantics { contentDescription = "${s.label} is ${if (on) "on" else "off"}" },
            ),
            contentAlignment = Alignment.Center,
        ) { Text(s.label, Modifier.padding(top = if (on == null) 0.dp else 3.dp), fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1, softWrap = false, color = if (on == false) c.onSurfaceVariant else c.onSurface) }
    }
}

/** One upright slider of the rail. */
private class RailSlider(
    val label: String, val value: Float, val range: ClosedFloatingPointRange<Float>, val color: Color,
    val onChange: (Float) -> Unit, val onDone: () -> Unit, val text: (Float) -> String,
    /** What it does, drawn inside; the values of the others picked with it. */
    val pic: SliderPic, val others: List<Float> = emptyList(),
    /** Its button: on or off (null = none), and what a tap on it does. */
    val on: Boolean? = null, val onToggle: () -> Unit = {},
    /** Faint, as it does nothing right now (moving it makes it count); not [enabled]: there is nothing it could set. */
    val idle: Boolean = false, val enabled: Boolean = true,
    /** What a bone adds to the Grid physics: in rows of their own. */
    val ofGrid: Boolean = false,
    /** What of the net it sets: shown on the picture while it is dragged. */
    val shows: NetPart? = null,
) {
    fun with(on: Boolean? = this.on, onToggle: () -> Unit = this.onToggle, idle: Boolean = this.idle, enabled: Boolean = this.enabled) =
        RailSlider(label, value, range, color, onChange, onDone, text, pic, others, on, onToggle, idle, enabled, ofGrid, shows)
}

private fun pct(v: Float) = "%.0f%%".format(v * 100)

/** The sliders of the mode: brush strength / size / target, or the picked bone's values. */
@Composable
private fun sliderSet(tool: BoneTool, boneSystem: BoneSystem, limit: Float?, vm: EditorViewModel, onSizePreview: (Boolean) -> Unit, bend: com.subspace.stickerlab.data.Effect?): List<RailSlider> {
    val bendSmooth = bend?.p("smooth") ?: 0.5f
    val grid = com.subspace.stickerlab.anim.GridPhysics.on(bend)
    val onTool: ((BoneTool) -> BoneTool) -> Unit = vm::setBoneTool
    val accent = MaterialTheme.colorScheme.primary
    // off = [none], the value at which it does nothing; on again = what it was before ([back] when that is not known)
    val kept = remember { HashMap<String, Float>() }
    fun RailSlider.switched(of: String, none: Float, back: Float): RailSlider {
        val on = kotlin.math.abs(value - none) > 1e-3f
        val key = "$of/$label"
        return with(on = on, onToggle = { if (on) { kept[key] = value; onChange(none) } else onChange(kept[key] ?: back); onDone() })
    }
    val strength = RailSlider("Str", tool.strength, 0.05f..1f, accent, { v -> onTool { it.copy(strength = v) } }, {}, ::pct, SliderPic.STRENGTH)
    val brushSize = RailSlider(
        "Size", tool.radius, 0.02f..0.25f, Color(0xFF26A69A),
        { v -> onSizePreview(true); onTool { it.copy(radius = v) } }, { onSizePreview(false) },
        { v -> "%.0f".format(v * 100) }, SliderPic.SIZE,
        // (a lasso has none)
        enabled = !tool.lasso,
    )
    return when (if (tool.picksBones) BoneMode.WIRE else tool.mode) {
        BoneMode.BRUSH -> {
            val painted = tool.brushChannels(limit != null)
            // every value of a bone: painted or not by its button; where to, once it is set (moving it means that)
            listOf(strength, brushSize) + BrushChannel.entries.filter { it != BrushChannel.LIMIT || limit != null }.map { c ->
                RailSlider(
                    channelShort(c), tool.targetOf(c), (if (c == BrushChannel.LIMIT) 0.05f else 0f)..1f, channelColor(c),
                    { v -> onTool { it.copy(targets = it.targets + (c to v), op = BrushOp.SET) } }, {}, ::pct, channelPic(c),
                    on = c in painted, onToggle = { onTool { it.toggleChannel(c, limit != null) } }, idle = tool.op != BrushOp.SET || c !in painted,
                )
            }
        }
        BoneMode.WEIGHT -> {
            val alpha = RailSlider(
                "Alpha", tool.cutAt, 0.02f..0.95f, Color(0xFFAB47BC), { v -> onTool { it.copy(cutAt = v) } }, {}, ::pct, SliderPic.ALPHA,
                on = tool.visibleOnly, onToggle = { onTool { it.copy(visibleOnly = !it.visibleOnly) } }, idle = !tool.visibleOnly,
            )
            val how = if (tool.lasso) listOf(RailSlider("Amount", tool.lassoAmount, 0.05f..1f, accent, { v -> onTool { it.copy(lassoAmount = v) } }, {}, ::pct, SliderPic.SHARE))
            else listOf(
                strength, brushSize,
                RailSlider(
                    "Weight", tool.target, 0f..1f, Color(boneSystem.colorOf(boneSystem.carrier(tool.weightBone) ?: "")),
                    { v -> onTool { it.copy(target = v, weightOp = WeightOp.SET) } }, {}, ::pct, SliderPic.SHARE, idle = tool.weightOp != WeightOp.SET,
                ),
            )
            (how + alpha).map { if (boneSystem.weightsOn) it else it.with(enabled = false) }
        }
        BoneMode.WIRE -> {
            // (none picked: they show what a new bone has)
            val b = boneSystem.bone(tool.bone)
            val at = b ?: com.subspace.stickerlab.data.Bone("", "", "")
            val picked = boneSystem.bones.filter { it.id in tool.bones }
            fun slider(c: BrushChannel, from: Float) = RailSlider(
                channelShort(c), boneValue(at, c) ?: limit ?: 1f, from..1f, channelColor(c), { v -> vm.tuneBones(c, v) }, vm::tuneDone, ::pct,
                channelPic(c), picked.filter { it.id != at.id }.mapNotNull { boneValue(it, c) }, enabled = b != null,
            )
            val own = picked.isNotEmpty() && picked.all { it.limit != null }
            listOf(BrushChannel.STIFFNESS, BrushChannel.SPRING, BrushChannel.STRETCH, BrushChannel.SQUISH).map {
                // (off: the middle for Stiff and Spring, as a new bone has it; none for the others)
                if (it == BrushChannel.STIFFNESS || it == BrushChannel.SPRING) slider(it, 0f).switched(at.id, 0.5f, 0.75f) else slider(it, 0f).switched(at.id, 0f, 0.5f)
            } + listOfNotNull(
                // (off: the effect's limit holds)
                if (limit == null) null else slider(BrushChannel.LIMIT, 0.05f).with(
                    on = own, idle = !own, onToggle = { vm.editOneBone(live = false) { it.copy(limit = if (own) null else it.limit ?: limit) } },
                ),
            ) + (if (!grid) emptyList() else listOf(
                // more or less than the Grid tool's sliders say (off: just that)
                Triple("Solid", BoneGrid.SOLID, SliderPic.NET to NET_BLUE), Triple("Edge", BoneGrid.EDGE, SliderPic.SKIN to SKIN_PINK), Triple("Bones", BoneGrid.PULL, SliderPic.FLOPPY to accent),
                Triple("Squish", BoneGrid.SQUISH, SliderPic.SQUISH to channelColor(BrushChannel.SQUISH)), Triple("Bounce", BoneGrid.BOUNCE, SliderPic.SPRING to channelColor(BrushChannel.SPRING)),
            ).map { (label, g, look) ->
                RailSlider(
                    label, g.get(at), -1f..1f, look.second, { v -> vm.tuneBones(g, v) }, vm::tuneDone, { v -> "%+.0f%%".format(v * 100) },
                    look.first, picked.filter { it.id != at.id }.map(g.get), enabled = b != null, ofGrid = true,
                    shows = when (g) { BoneGrid.SOLID -> NetPart.SOLID; BoneGrid.EDGE -> NetPart.EDGE; BoneGrid.PULL -> NetPart.BONES; BoneGrid.SQUISH -> NetPart.SQUISH; BoneGrid.BOUNCE -> NetPart.BOUNCE },
                ).switched("net/${at.id}", 0f, 0.3f)
            })
        }
        BoneMode.ANIMATE -> {
            val idx by vm.index.collectAsStateWithLifecycle()
            val tree = boneSystem.tree()
            val id = boneSystem.bone(tool.selectedBone)?.id
            val i = tree.indexOfFirst { it.bone.id == id }
            val t = vm.playTime(idx)
            fun now(v: FloatArray) = v.getOrElse(i) { 0f }
            listOf(
                RailSlider("Turn", now(boneSystem.anim.angles(tree, t)), -180f..180f, accent, { v -> id?.let { vm.animSetHere(it, angle = v) } }, vm::commit, { v -> "%.0f°".format(v) }, SliderPic.TURN, enabled = i >= 0),
                RailSlider("Stretch", now(boneSystem.anim.stretches(tree, t)), com.subspace.stickerlab.anim.BoneDrag.MIN_STRETCH..com.subspace.stickerlab.anim.BoneDrag.MAX_STRETCH, Color(0xFF00C853), { v -> id?.let { vm.animSetHere(it, stretch = v) } }, vm::commit, ::pct, SliderPic.STRETCH, enabled = i >= 0),
            )
        }
        BoneMode.PARTS -> (boneSystem.parts.firstOrNull { it.id == tool.part } ?: tool.nextPart).let { at ->
            val rest = boneSystem.parts.filter { it.id in tool.parts && it.id != at.id }
            fun slider(label: String, pic: SliderPic, get: (com.subspace.stickerlab.data.StiffPart) -> Float, range: ClosedFloatingPointRange<Float>, color: Color, text: (Float) -> String, none: Float, back: Float, shows: NetPart? = null, set: (com.subspace.stickerlab.data.StiffPart, Float) -> com.subspace.stickerlab.data.StiffPart) =
                RailSlider(label, get(at), range, color, { n -> vm.bonePart { p -> set(p, n) } }, vm::commit, text, pic, rest.map(get), shows = shows).switched(at.id, none, back)
            val shift = { v: Float -> "%+.2f".format(v) }
            when (if (grid) tool.areaTab else tool.areaTab.coerceAtMost(1)) {
                1 -> listOf(
                    slider("Floppy", SliderPic.FLOPPY, { it.floppy }, 0f..2f, accent, { "%.2f".format(it) }, 1f, 1.5f) { p, v -> p.copy(floppy = v) },
                    slider("Stiff", SliderPic.STIFF, { it.stiff }, -0.5f..0.5f, channelColor(BrushChannel.STIFFNESS), shift, 0f, 0.25f) { p, v -> p.copy(stiff = v) },
                    slider("Spring", SliderPic.SPRING, { it.spring }, -0.5f..0.5f, channelColor(BrushChannel.SPRING), shift, 0f, 0.25f) { p, v -> p.copy(spring = v) },
                    slider("Limit", SliderPic.LIMIT, { it.turn }, 0.05f..1f, channelColor(BrushChannel.LIMIT), ::pct, 1f, 0.5f) { p, v -> p.copy(turn = v) },
                )
                2 -> listOf(
                    slider("Edge", SliderPic.SKIN, { it.skin }, 0f..1f, SKIN_PINK, ::pct, 0f, 0.5f, NetPart.EDGE) { p, v -> p.copy(skin = v) },
                    slider("Solid", SliderPic.NET, { it.hold }, -0.5f..0.5f, NET_BLUE, shift, 0f, 0.25f, NetPart.SOLID) { p, v -> p.copy(hold = v) },
                    slider("Jiggle", SliderPic.JIGGLE, { it.jiggle }, 0f..1f, SKIN_PINK, ::pct, 0f, 0.6f, NetPart.SQUISH) { p, v -> p.copy(jiggle = v) },
                )
                else -> listOfNotNull(
                    slider("Rigid", SliderPic.RIGID, { it.amount }, 0f..1f, channelColor(BrushChannel.STIFFNESS), ::pct, 0f, 1f) { p, v -> p.copy(amount = v) },
                    slider("Blend", SliderPic.BLEND, { it.blend }, 0f..1f, accent, ::pct, 0f, com.subspace.stickerlab.data.StiffPart.BLEND) { p, v -> p.copy(blend = v) },
                    // (painted weights have no Smooth skin; off: the effect's)
                    if (boneSystem.weightsOn) null else slider("Smooth", SliderPic.SMOOTH, { it.smooth ?: bendSmooth }, 0f..1f, channelColor(BrushChannel.STRETCH), ::pct, 0f, 0.5f) { p, v -> p.copy(smooth = v) }
                        .with(on = at.smooth != null, idle = at.smooth == null, onToggle = { vm.bonePart(live = false) { p -> p.copy(smooth = if (at.smooth != null) null else bendSmooth) } }),
                )
            }
        }
        BoneMode.GRID -> if (bend == null) emptyList() else {
            fun slider(label: String, key: String, pic: SliderPic, color: Color, back: Float, shows: NetPart) =
                RailSlider(label, bend.p(key), 0f..1f, color, { v -> vm.setGrid(tool.elementId, key, v, live = true) }, vm::commit, ::pct, pic, enabled = grid, shows = shows).switched(tool.elementId, 0f, back)
            listOf(
                slider("Solid", "gridHold", SliderPic.NET, NET_BLUE, 0.4f, NetPart.SOLID),
                slider("Edge", "gridSkin", SliderPic.SKIN, SKIN_PINK, 0.4f, NetPart.EDGE),
                slider("Squish", "gridSquish", SliderPic.SQUISH, channelColor(BrushChannel.SQUISH), 0.5f, NetPart.SQUISH),
                slider("Bounce", "gridBounce", SliderPic.SPRING, channelColor(BrushChannel.SPRING), 0.6f, NetPart.BOUNCE),
                slider("Bones", "gridPull", SliderPic.FLOPPY, accent, 0.5f, NetPart.BONES),
            )
        }
        else -> emptyList()
    }
}

/** What the sliders of the Grid physics do. */
internal const val NET_INFO = "The picture is a net of points. The bones carry it, and it swings along.\n\n" +
    "Solid: how strongly the points hold on to each other. Low: like jelly, every spot moves on its own. High: like rubber, it moves as one piece.\n\n" +
    "Edge: the same for the picture's outline only, like a firm skin around a soft inside. It shows once it is well above Solid.\n\n" +
    "Squish: how far the picture falls behind its bones.\n\n" +
    "Bounce: how long it goes on swinging.\n\n" +
    "Bones: how much the swinging picture turns the bones. Off: they ignore it. High: long hair or a tail drags its bone along. Bones with keyframes never follow.\n\n" +
    "On the picture, in the colors of the sliders: thick lines are solid, the pink outline is the edge, a big red dot falls far behind, a wide yellow ring around it swings for long, and a glow is around the bones that get turned. " +
    "While you drag a slider, its part stands out.\n\n" +
    "The Grid tool sets them for all bones. In Wires, a bone's own ones, in the lower rows, are added to that: +20% is more than the others, -20% less. An area can have its own Edge, and more or less Solid (Area, Grid). Its Jiggle makes the inside loose and springy: nothing at the area's edge, the most in its middle."

private val NET_BLUE = NetPart.SOLID.color!!
private val SKIN_PINK = NetPart.EDGE.color!!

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

/** A tool of the bar: rounded, icon over a small label, in its group's [color]; filled while picked. */
@Composable
private fun ModeButton(icon: ImageVector, label: String, selected: Boolean, color: Color, tall: androidx.compose.ui.unit.Dp, wide: androidx.compose.ui.unit.Dp = 41.dp, onClick: () -> Unit) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val icons = if (selected) Color.Black.copy(alpha = 0.85f) else androidx.compose.ui.graphics.lerp(color, if (dark) Color.White else Color.Black, if (dark) 0.2f else 0.45f)
    Column(
        Modifier.width(wide).height(tall).clip(RoundedCornerShape(13.dp)).background(if (selected) color else color.copy(alpha = 0.14f)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, label, Modifier.size(18.dp), tint = icons)
        Text(label, fontSize = 8.sp, lineHeight = 9.sp, color = if (selected) icons else MaterialTheme.colorScheme.onSurface, maxLines = 1)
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
    /** It stays on or off ([toggleMark]); false: it does something. */
    mark: Boolean = true,
    color: Color? = null, holdMark: Boolean = true, onLongClick: (() -> Unit)? = null, modifier: Modifier = Modifier,
    /** What it does, when [label] does not say it. */
    says: String? = null, onClick: () -> Unit,
) {
    // [color]: picked = filled with it, else a light tint of it
    val bg = when {
        color != null -> if (selected) color else color.copy(alpha = 0.2f)
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        color != null && selected -> if (color.luminance() > 0.45f) Color.Black else Color.White
        selected -> MaterialTheme.colorScheme.onPrimary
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
    Box(
        modifier.fillMaxWidth().heightIn(min = if (icon != null) 38.dp else 28.dp).clip(RoundedCornerShape(9.dp)).background(bg).toggleMark(selected.takeIf { mark }).then(touch)
            .holdHint(onLongClick != null && holdMark, inset = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.padding(start = 1.dp, end = 1.dp, top = if (mark) 4.dp else 2.dp, bottom = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) Icon(icon, says, Modifier.size(15.dp), tint = fg)
            RailName(label, fg)
        }
    }
}

/** A name in the narrow rail: small, on two lines where it has two words. */
@Composable
private fun RailName(label: String, color: Color) = Text(
    label, fontSize = if (label.split(' ').any { it.length > 8 }) 7.5.sp else 8.5.sp, lineHeight = 9.5.sp, letterSpacing = (-0.1).sp, textAlign = TextAlign.Center, maxLines = 2, color = color,
)

/** A lying slider of the rail for a whole number, its name and value written in it. */
@Composable
private fun RailLine(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val change by rememberUpdatedState(onChange)
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.fillMaxWidth().height(26.dp).clip(shape).background(c.surfaceVariant).border(1.dp, c.outlineVariant, shape)
            .pointerInput(range) {
                fun set(x: Float) = change((range.first + (x / size.width).coerceIn(0f, 1f) * (range.last - range.first)).roundToInt())
                awaitEachGesture {
                    val down = awaitFirstDown(); down.consume(); set(down.position.x)
                    while (true) {
                        val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        set(ch.position.x); ch.consume()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth((value - range.first + 0.5f) / (range.last - range.first + 1f)).background(c.primary.copy(alpha = 0.35f)))
        Text("$label $value", fontSize = 10.sp, maxLines = 1, color = c.onSurface)
    }
}

/** Choices of one kind as one joined bar, below each other or [across] in a row; [icons] over the names. */
@Composable
private fun OpRow(labels: List<String>, selected: Int, across: Int = 1, icons: List<ImageVector>? = null, onSelect: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(9.dp)
    val tall = if (icons != null) 36.dp else 25.dp
    Column(Modifier.fillMaxWidth().clip(shape).background(c.surfaceVariant).border(1.dp, c.outlineVariant, shape)) {
        labels.withIndex().chunked(across).forEachIndexed { r, row ->
            if (r > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.outlineVariant))
            Row(Modifier.fillMaxWidth()) {
                row.forEachIndexed { k, (i, l) ->
                    val sel = i == selected; val ink = if (sel) c.onPrimary else c.onSurfaceVariant
                    if (k > 0) Box(Modifier.width(1.dp).height(tall).background(c.outlineVariant))
                    Column(
                        Modifier.weight(1f).height(tall).background(if (sel) c.primary else Color.Transparent).toggleMark(sel).clickable { onSelect(i) }.padding(top = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        if (icons != null) Icon(icons[i], null, Modifier.size(15.dp), tint = ink)
                        Text(l, fontSize = if (icons != null) 9.sp else 10.sp, lineHeight = 11.sp, color = ink, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

/** More (green, or yellow for springiness) and less (red) with each stroke. */
@Composable
private fun PlusMinus(more: Boolean, plus: Color, onChange: (Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        SignTile(Icons.Filled.Add, "More", plus, more, Modifier.clickable { onChange(true) })
        SignTile(Icons.Filled.Remove, "Less", MINUS_RED, !more, Modifier.clickable { onChange(false) })
    }
}

/**
 * Every "+", "−" and "New" of the rail: a tile in its [tone], filled while it is picked ([on]; null = it does something, and is filled while
 * [lit]). [touch] = what it does; [says] = read out instead of its name.
 */
@Composable
private fun SignTile(icon: ImageVector, label: String, tone: Color, on: Boolean?, touch: Modifier, says: String = label, lit: Boolean = on == true, enabled: Boolean = true) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val ink = if (lit) (if (tone.luminance() > 0.45f) Color.Black else Color.White) else androidx.compose.ui.graphics.lerp(tone, if (dark) Color.White else Color.Black, if (dark) 0.45f else 0.2f)
    val shape = RoundedCornerShape(9.dp)
    Column(
        Modifier.fillMaxWidth().height(34.dp).alpha(if (enabled) 1f else 0.4f).clip(shape).background(if (lit) tone else tone.copy(alpha = 0.22f)).border(1.dp, tone.copy(alpha = 0.7f), shape).toggleMark(on).then(touch).padding(top = if (on == null) 0.dp else 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, says, Modifier.size(15.dp), tint = ink)
        Text(label, fontSize = 8.sp, lineHeight = 9.sp, maxLines = 1, softWrap = false, color = ink)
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
    RailGroup("Joints") {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        SignTile(
            Icons.Filled.Add, "Add", PLUS_GREEN, null, says = "Add a joint: drag it out, or tap",
            touch = Modifier.onGloballyPositioned { boxPos = it.positionInRoot() }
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
        )
        SignTile(
            Icons.Filled.Remove, "Remove", MINUS_RED, null, says = "Remove the picked joint, or drop one here", lit = trashHot, enabled = trashHot || tool.selectedJoint != null,
            touch = Modifier.onGloballyPositioned { onTrashRect(it.boundsInRoot()) }.clickable(enabled = tool.selectedJoint != null) { vm.deleteJoint() },
        )
    }
    RailChoice("Unlink", Icons.Filled.LinkOff, false, mark = false) { vm.unlinkJoint() }
    }
}

/** The bones let go of what they only reach across a transparent gap (automatic weights). */
@Composable
private fun GapsChoice(el: Element, vm: EditorViewModel) {
    val bend = el.mods.firstOrNull { it.type == com.subspace.stickerlab.data.EffectType.BEND } ?: return
    if (el.boneSystem.weightsOn) return
    val on = bend.p("gaps") > 0.5f
    RailChoice("Cut at gaps", Icons.Filled.ContentCut, on) { vm.setBoneGaps(el.id, !on) }
}

/** Area mode: what a line does (new area / add / remove), which sliders show, what is done to all the picked ones. */
@Composable
private fun PartTools(tool: BoneTool, el: Element, vm: EditorViewModel) {
    val scheme = MaterialTheme.colorScheme
    RailGroup("Draw area") { DrawChoice(tool.areaDraw, "Area") { d -> vm.setBoneTool { it.copy(areaDraw = d) } }; LassoLine(tool, vm) }
    // the outline's point touched last: round, or a corner whose two handles go their own ways
    val outline = el.boneSystem.parts.firstOrNull { it.id == tool.part }?.takeIf { !tool.multi && tool.areaDraw == AreaDraw.NEW }
    outline?.lines?.getOrNull(tool.curvePoint.first)?.let { l -> androidx.compose.runtime.remember(l) { l.curvePoints() } }?.getOrNull(tool.curvePoint.second)?.let { c ->
        RailGroup("Picked point") {
            OpRow(listOf("Smooth", "Sharp"), if (c.smooth) 0 else 1) { i -> vm.setCurveSharp(i == 1) }
            RailChoice("All alike", null, false, says = if (c.smooth) "Make all points smooth" else "Make all points sharp", mark = false) { vm.setCurveSharp(!c.smooth, all = true) }
        }
    }
    // (which sliders are below, its shape and hold or how it moves: the tabs above them)
    if (tool.areaTab > 0 && (el.boneSystem.parts.firstOrNull { it.id == tool.part } ?: tool.nextPart).let { it.moves || it.hold != 0f || it.jiggle > 0f })
        RailChoice("Reset", null, false, says = "Reset the area's motion", mark = false) { vm.bonePart(live = false) { it.still() } }
    GapsChoice(el, vm)
    if (tool.multi && el.boneSystem.parts.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        val all = tool.parts.size == el.boneSystem.parts.size
        RailChoice(if (all) "None" else "All", null, false, mark = false) {
            vm.setBoneTool { it.copy(pickedParts = if (all) emptySet() else el.boneSystem.parts.map { p -> p.id }.toSet()) }
        }
        if (tool.parts.isNotEmpty()) RailChoice("${tool.parts.size}", Icons.Filled.Delete, false, says = "Delete ${tool.parts.size} areas", mark = false) { vm.deleteBoneParts(tool.parts) }
    }
    Text(if (el.boneSystem.parts.isEmpty()) "No areas yet" else "Areas", fontSize = 9.sp, color = scheme.onSurfaceVariant)
}

/** The areas in their colors, under the bone each belongs to (a bone with only one: in brackets in its button), in the order of the bones: a tap picks one, holding it several. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun AreaList(tool: BoneTool, el: Element, vm: EditorViewModel) {
    val scheme = MaterialTheme.colorScheme
    val system = el.boneSystem
    val groups = remember(system.parts, system.bones, system.joints) { system.parts.groupBy { system.boneOf(it) }.entries.sortedBy { (b, _) -> system.strands.order[b?.id] ?: Int.MAX_VALUE } }
    groups.forEach { (bone, parts) ->
        fun nameOf(b: com.subspace.stickerlab.data.Bone) = system.nameOf(b).removePrefix("Bone ")
        val alone = parts.size == 1
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (bone != null && !alone) Row(Modifier.height(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Color(system.colorOf(bone.id))))
            Text(nameOf(bone), Modifier.padding(start = 4.dp), fontSize = 9.sp, lineHeight = 10.sp, maxLines = 1, color = scheme.onSurfaceVariant)
        }
        parts.forEachIndexed { i, p -> val on = p.id in tool.parts
        val color = Color(p.color)
        Column(
            (if (bone == null || alone) Modifier else Modifier.hangsOn(Color(system.colorOf(bone.id)), last = i == parts.lastIndex)).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (on) color.copy(alpha = 0.3f) else Color.Transparent)
                .border(if (on) 2.5.dp else 1.5.dp, color, RoundedCornerShape(8.dp))
                // tap: this one (or not any more); hold: several
                .combinedClickable(
                    onClick = { vm.setBoneTool { if (it.multi) it.tapPart(p.id) else it.copy(selectedPart = if (on) null else p.id) } },
                    onLongClick = { vm.setBoneTool { t -> t.startMulti().let { it.copy(pickedParts = it.pickedParts + p.id) } } },
                ).padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Area ${p.slot + 1}" + if (bone != null && alone) " (${nameOf(bone)})" else "", fontSize = 9.sp, lineHeight = 10.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
            Box(Modifier.fillMaxWidth().height(24.dp).clickable { vm.deleteBonePart(p.id) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Delete, "Delete area ${p.slot + 1}", Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
            }
        } }
    } }
}

/** Room at the left with a line in [color] down from what it hangs on and over to it; it goes on to the next unless it is the [last]. */
private fun Modifier.hangsOn(color: Color, last: Boolean) = drawBehind {
    val x = 2.5.dp.toPx(); val y = size.height / 2; val w = 1.5.dp.toPx()
    drawLine(color, Offset(x, -4.dp.toPx()), Offset(x, if (last) y else size.height), w)
    drawLine(color, Offset(x, y), Offset(8.dp.toPx(), y), w)
}.padding(start = 8.dp)

/** Grid mode: the net on or off, how fine it is; what it does is on the sliders below. */
@Composable
private fun GridTools(el: Element, vm: EditorViewModel) {
    val bend = el.mods.firstOrNull { it.type == com.subspace.stickerlab.data.EffectType.BEND } ?: return
    val on = com.subspace.stickerlab.anim.GridPhysics.on(bend)
    RailChoice(if (on) "Grid on" else "Grid off", Icons.Filled.Grid4x4, on, says = "Grid physics") { vm.setGrid(el.id, "physics", if (on) 0f else 1f) }
    if (!on) return
    RailGroup("Net points") {
        OpRow(listOf("Coarse", "Medium", "Fine"), bend.i("gridRes")) { i -> vm.setGrid(el.id, "gridRes", i.toFloat()) }
    }
    GapsChoice(el, vm)
}

/** Cuts mode: how the next one is drawn, then the cuts in the picture. */
@Composable
private fun CutTools(tool: BoneTool, el: Element, vm: EditorViewModel) {
    val scheme = MaterialTheme.colorScheme
    RailGroup("Draw a cut") {
        OpRow(listOf("Free", "Straight"), if (tool.straightCut) 1 else 0) { i -> vm.setBoneTool { it.copy(straightCut = i == 1) } }
        GapsChoice(el, vm)
    }
    val cuts = el.boneSystem.cuts
    RailGroup(if (cuts.isEmpty()) "No cuts yet" else "Cuts made") {
    cuts.forEachIndexed { i, c ->
        val on = c.id == tool.selectedCut
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (on) scheme.primary.copy(alpha = 0.3f) else scheme.surfaceVariant)
                .clickable { vm.setBoneTool { it.copy(selectedCut = if (on) null else c.id) } }.padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Cut ${i + 1}", fontSize = 10.sp, maxLines = 1, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
            Box(Modifier.fillMaxWidth().height(24.dp).clickable { vm.deleteBoneCut(c.id) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Delete, "Delete cut ${i + 1}", Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
            }
        }
    }
    if (cuts.size > 1) RailChoice("Delete all", Icons.Filled.Delete, false, mark = false) { vm.deleteBoneCut(null) }
    }
}

/** Several are being picked: all of them, or none. */
@Composable
private fun PickAll(all: Boolean, onPick: (Boolean) -> Unit) = RailChoice(if (all) "Pick none" else "Pick all", null, false, mark = false) { onPick(!all) }

/** The color of the rail's groups: that of the picked tool's group in the bar. */
private val LocalRailColor = androidx.compose.runtime.staticCompositionLocalOf { Color.Gray }

private fun groupColor(m: BoneMode) = TOOL_GROUPS.firstOrNull { m in it.second }?.first ?: RECORD_RED

/** Tools of the rail that belong together, framed as the groups of the tool bar are; [title] says for what. */
@Composable
private fun RailGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    val color = LocalRailColor.current
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(color.copy(alpha = 0.10f)).border(1.dp, color.copy(alpha = 0.45f), shape).padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(title, fontSize = 8.5.sp, lineHeight = 10.sp, letterSpacing = (-0.1).sp, fontWeight = FontWeight.Medium, maxLines = 3, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
        content()
    }
}

/** What a drawn line does: something new, added, taken off. The same for every lasso ([says] = in front of the name when read out). */
@Composable
private fun DrawChoice(picked: AreaDraw, says: String, onPick: (AreaDraw) -> Unit) {
    val blue = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AreaDraw.entries.forEach { d ->
            // (New in the app's blue, Add green, Remove red)
            val (icon, tone) = when (d) { AreaDraw.NEW -> Icons.Filled.Gesture to blue; AreaDraw.ADD -> Icons.Filled.Add to PLUS_GREEN; AreaDraw.REMOVE -> Icons.Filled.Remove to MINUS_RED }
            SignTile(icon, if (d == AreaDraw.REMOVE) "Less" else d.label, tone, picked == d, Modifier.clickable { onPick(d) }, says = "$says: ${d.label}")
        }
    }
}

/** A tool of a group: its icon over its name; [says] = what it does. */
@Composable
private fun GroupTool(label: String, icon: ImageVector, says: String, on: Boolean? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val fg = (if (on == true) scheme.onPrimary else scheme.onSurfaceVariant).copy(alpha = if (enabled) 1f else 0.38f)
    Column(
        Modifier.fillMaxWidth().heightIn(min = 36.dp).clip(RoundedCornerShape(8.dp))
            .background(if (on == true) scheme.primary else scheme.surfaceVariant).toggleMark(on).clickable(enabled, onClick = onClick).padding(top = if (on == null) 2.dp else 4.dp, bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, says, Modifier.size(15.dp), tint = fg)
        RailName(label, fg)
    }
}

/** Picking bones: a line around them, all but them, on along the connected ones, back along them; how far, and what the line does. */
@Composable
private fun PickTools(tool: BoneTool, boneSystem: BoneSystem, vm: EditorViewModel) {
    RailGroup("Select") {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            GroupTool("Lasso", Icons.Filled.Gesture, "Pick with a lasso", tool.pickLasso) { vm.setBoneTool { it.copy(pickLasso = !it.pickLasso) } }
            GroupTool("Invert", Icons.Filled.Flip, "Invert: pick all the others") { vm.pickOthers() }
        }
        if (tool.pickLasso) {
            DrawChoice(tool.pickDraw, "Lasso") { d -> vm.setBoneTool { it.copy(pickDraw = d) } }
            LassoLine(tool, vm)
            // what of a bone has to be inside the line
            OpRow(listOf("Joint", "Bone"), if (tool.pickWhole) 1 else 0) { i -> vm.setBoneTool { it.copy(pickWhole = i == 1) } }
        }
        if (tool.multi) PickAll(boneSystem.bones.isNotEmpty() && tool.bones.size == boneSystem.bones.size) { all -> vm.setBoneTool { it.copy(pickedBones = if (all) boneSystem.bones.map { b -> b.id }.toSet() else emptySet()) } }
    }
    RailGroup("Extend selection") {
        val any = tool.bones.isNotEmpty()
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            GroupTool("To body", AppIcons.AlongToBody, "Pick on toward the body", enabled = any) { vm.pickAlong(back = true) }
            GroupTool("To tip", AppIcons.AlongToTip, "Pick on toward the tip, the straightest way", enabled = any) { vm.pickAlong(back = false) }
        }
        Column {
            GroupTool("Stop at branch", Icons.Filled.CallSplit, if (tool.pickToBranch) "Stops where bones branch off" else "Goes to the end", tool.pickToBranch) { vm.setBoneTool { it.copy(pickToBranch = !it.pickToBranch) } }
        }
    }
}

/** Wires mode: picking bones; the picked ones (their sliders are below): cut, name, whether those joined to them follow ([BoneTool.spread]). */
@Composable
private fun WireTools(tool: BoneTool, boneSystem: BoneSystem, vm: EditorViewModel) {
    PickTools(tool, boneSystem, vm)
    val b = boneSystem.bone(tool.bone)
    val picked = boneSystem.bones.filter { it.id in tool.bones }
    RailGroup(if (b == null) (if (tool.multi) "Edit: tap bones" else "Edit: tap a bone") else if (picked.size > 1) "Edit ${picked.size} bones" else "Edit ${boneSystem.nameOf(b)}") {
        RailChoice("Spread", Icons.Filled.Hub, tool.spread, says = "The bones connected to it change in part too") { vm.setBoneTool { it.copy(spread = !it.spread) } }
        if (tool.spread) RailLine("Distance", tool.spreadReach, SPREAD_REACH) { v -> vm.setBoneTool { it.copy(spreadReach = v) } }
        if (b == null) return@RailGroup
        RailChoice(if (picked.size > 1) "Cut ${picked.size}" else "Cut", Icons.Filled.ContentCut, false, mark = false) { vm.deleteBone() }
        var naming by remember { mutableStateOf(false) }
        RailChoice("Rename", Icons.Filled.Edit, false, mark = false) { naming = true }
        if (naming) BoneNameDialog(boneSystem, picked.map { it.id }.toSet(), { naming = false }) { vm.setBoneNames(tool.elementId, it) }
        val free = picked.all { it.weightless }
        RailChoice("Weightless", null, free, says = if (free) "Weightless: only joins other bones" else "Make it only join other bones, without carrying the picture") {
            vm.setWeightless(tool.elementId, tool.bones, !free)
        }
    }
}

/** Animate mode: record, how a grabbed bone moves, rest pose; the bone picked. */
@Composable
private fun AnimateTools(tool: BoneTool, boneSystem: BoneSystem, vm: EditorViewModel) {
    RailChoice("Record", Icons.Filled.FiberManualRecord, tool.record, color = RECORD_RED) { vm.setRecording(!tool.record) }
    RailGroup("Move bones") {
    com.subspace.stickerlab.anim.BoneMove.entries.let { all -> OpRow(all.map { it.label }, tool.moveTool.ordinal) { i -> vm.setBoneMove(all[i]) } }
    com.subspace.stickerlab.ui.common.InfoButton(
        when (tool.moveTool) {
            com.subspace.stickerlab.anim.BoneMove.LOCKED -> "Keeps its length: the tip circles its root."
            com.subspace.stickerlab.anim.BoneMove.FREE -> "The tip follows the finger: turns and stretches."
            com.subspace.stickerlab.anim.BoneMove.SPREAD -> "Its parents turn with it, in equal shares."
        }, size = 24.dp,
    )
    }
    RailChoice("Rest pose", Icons.Filled.Replay, false, mark = false) { vm.animRestPose() }
    val b = boneSystem.bone(tool.selectedBone)
    Text(b?.let { boneSystem.nameOf(it) } ?: "Tap a bone", fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 2, textAlign = TextAlign.Center)
}

/** Paint with the finger, or draw a line around what is meant. */
@Composable
private fun BrushOrLasso(tool: BoneTool, vm: EditorViewModel) {
    OpRow(listOf("Brush", "Lasso"), if (tool.lasso) 1 else 0) { i -> vm.setBoneTool { it.copy(lasso = i == 1) } }
    if (tool.lasso) LassoLine(tool, vm)
}

/** How a lasso is drawn: in one go, or corner by corner; then closing it and taking the last corner back. The same for every lasso. */
@Composable
private fun LassoLine(tool: BoneTool, vm: EditorViewModel) {
    OpRow(listOf("Free", "Points"), if (tool.pointLasso) 1 else 0) { i -> vm.setBoneTool { it.copy(pointLasso = i == 1) } }
    if (tool.pointLasso) Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        GroupTool("Close", Icons.Filled.Check, "Close the line", enabled = tool.lassoPoints.size >= 3, onClick = vm::closeLasso)
        GroupTool("Undo", Icons.AutoMirrored.Filled.Undo, "Take the last point back", enabled = tool.lassoPoints.isNotEmpty(), onClick = vm::undoLassoPoint)
    }
}

/** Weight mode: on / off, the brush (Add / Set / Blur / Smear, + / −) and the bone painted. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeightTools(tool: BoneTool, el: Element, vm: EditorViewModel) {
    val boneSystem = el.boneSystem
    if (!boneSystem.weightsOn) {
        com.subspace.stickerlab.ui.common.InfoButton("Painted weights are an alternative to the automatic blend.", size = 24.dp)
        RailChoice("Turn on", null, true, mark = false) { vm.setWeightsOn(el.id, true) }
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
            RailChoice("Weigh new", null, true, mark = false, color = Color(0xFFFFA000)) { vm.weighNewBones(el.id) }
        }
    }
    RailGroup("Paint with") {
    BrushOrLasso(tool, vm)
    if (tool.lasso) com.subspace.stickerlab.anim.LassoOp.entries.let { ops -> OpRow(ops.map { it.label }, tool.lassoOp.ordinal) { i -> vm.setBoneTool { it.copy(lassoOp = ops[i]) } } }
    else OpRow(WeightOp.entries.map { it.label }, tool.weightOp.ordinal) { i -> vm.setBoneTool { it.copy(weightOp = WeightOp.entries[i]) } }
    if (!tool.lasso) Column(
        Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(9.dp))
            .background(if (tool.falloffOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable { vm.setBoneTool { it.copy(falloffOpen = !it.falloffOpen) } },
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val ink = if (tool.falloffOpen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        FalloffIcon(tool.falloff, Modifier.size(26.dp, 14.dp), ink)
        RailName("Falloff", ink)
    }
    if (!tool.lasso && tool.weightOp == WeightOp.ADD) PlusMinus(tool.more, PLUS_GREEN) { v -> vm.setBoneTool { it.copy(more = v) } }
    }
    // the bone painted: the body first, then every bone in its color
    val picked = boneSystem.carrier(tool.weightBone)
    RailGroup("Bone to paint") {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        (listOf("") + boneSystem.bones.map { it.id }).forEachIndexed { i, id ->
            if (boneSystem.bone(id)?.weightless == true) return@forEachIndexed
            val sel = id == picked
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(Color(boneSystem.colorOf(id)))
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
    RailChoice("Bone colors", null, tool.boneColors) { vm.setBoneTool { it.copy(boneColors = !it.boneColors) } }
    }
    RailGroup("All weights") {
        RailChoice("Cut at gaps", Icons.Filled.ContentCut, false, mark = false) { vm.cutWeightsAtGaps() }
        RailChoice("Reset", null, false, mark = false) { vm.setWeightsOn(el.id, true, reset = true) }
        RailChoice("Off", null, false, mark = false) { vm.setWeightsOn(el.id, false) }
    }
}

/** How much of its column an upright slider with a picture takes. */
private const val SLIM = 0.7f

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
    enabled: Boolean = true,
    valueText: (Float) -> String = { "%.2f".format(it) },
) {
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
    val r by rememberUpdatedState(range)
    val frac = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 9.sp, maxLines = 1, softWrap = false, letterSpacing = (-0.2).sp, overflow = androidx.compose.ui.text.style.TextOverflow.Visible, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // (touched anywhere in its column, also beside a slim one)
        Box(
            Modifier.weight(1f).then(if (pic == null) Modifier.width(22.dp) else Modifier.fillMaxWidth()).padding(vertical = 2.dp)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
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
            contentAlignment = Alignment.Center,
        ) {
            val shape = RoundedCornerShape(if (pic == null) 11.dp else 7.dp)
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(if (pic == null) 1f else SLIM).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)
                    .then(if (pic == null) Modifier else Modifier.border(1.dp, androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.outlineVariant, color, 0.5f), shape)),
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
        }
        Text(valueText(value), fontSize = 9.sp, maxLines = 1)
    }
}
