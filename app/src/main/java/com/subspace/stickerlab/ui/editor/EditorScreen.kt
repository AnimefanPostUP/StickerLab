package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.home.SettingsHeader
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.zIndex
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import com.subspace.stickerlab.ui.common.rememberHoldMarks
import com.subspace.stickerlab.ui.common.LocalHoldMarks
import com.subspace.stickerlab.ui.common.holdHint
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import com.subspace.stickerlab.data.ElementKind
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.DropdownMenu
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Settings
import com.subspace.stickerlab.ui.home.SettingsContent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.Edit
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.draw.scale
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Public
import com.subspace.stickerlab.ui.common.NavLook
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.PatternPlace
import com.subspace.stickerlab.data.Prefab
import com.subspace.stickerlab.data.ClipKind
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.stepOf
import com.subspace.stickerlab.ui.common.LocalPropHost
import com.subspace.stickerlab.ui.common.PropHost
import com.subspace.stickerlab.ui.common.AppIcons
import com.subspace.stickerlab.ui.common.ColorPickerPanel
import com.subspace.stickerlab.ui.common.ColorRequest
import com.subspace.stickerlab.ui.common.FillSlider
import com.subspace.stickerlab.ui.common.HoverPanel
import com.subspace.stickerlab.ui.common.gripDrag
import com.subspace.stickerlab.ui.common.Tracks

/** A tab's pastel color (null = plain: the hierarchy stays white). Motion and Effects are close: both are what is put on an element. */
private fun tabPastel(t: EditorTab): Color? = when (t) {
    EditorTab.LAYERS -> null
    EditorTab.ELEMENT -> Color(0xFFFFD6A8) // peach
    EditorTab.MOTION -> Color(0xFFC9B6FF) // lavender
    EditorTab.EFFECTS -> Color(0xFFB9C0FF) // periwinkle
    EditorTab.BONES -> Color(0xFFFFC2D6) // pink
    EditorTab.LIBRARY -> Color(0xFFF6ECA0) // butter
    EditorTab.OUTPUT -> Color(0xFFB5EBC8) // mint
}

/** [isOn] / [toggle]: the effect group that tapping the open tab again switches off / on (of the selected element). */
private enum class EditorTab(
    val label: String,
    val icon: ImageVector,
    val isOn: ((EditorUi) -> Boolean)? = null,
    val toggle: ((AnimDoc, String?, Boolean) -> AnimDoc)? = null,
) {
    LAYERS("Layers", AppIcons.Hierarchy),
    ELEMENT("Element", Icons.Filled.Tune),
    /** Only for an element with Bones: the bone system's settings and its bones. */
    BONES(
        "Bones", Icons.Filled.Accessibility,
        { u -> u.selected?.mods?.firstOrNull { it.type == com.subspace.stickerlab.data.EffectType.BEND }?.on ?: true },
        { d, id, v ->
            if (id == null) d else d.updateElement(id) { e ->
                e.copy(mods = e.mods.map { if (it.type == com.subspace.stickerlab.data.EffectType.BEND) it.copy(on = v) else it })
            }
        },
    ),
    MOTION(
        "Motion", Icons.Filled.Animation, { it.selected?.motion?.on ?: true },
        { d, id, v -> if (id == null) d else d.updateElement(id) { e -> e.copy(motion = e.motion.copy(on = v)) } },
    ),
    EFFECTS(
        // the master switch: each effect keeps its own on / off ([com.subspace.stickerlab.data.FxSwitch])
        "Effects", Icons.Filled.AutoAwesome, { u -> u.selected?.fxOn ?: true },
        { d, id, v -> if (id == null) d else d.updateElement(id) { e -> e.copy(fxOn = v) } },
    ),
    /** Media, Anchors, Globals (values marked as global, and variables) and Prefabs, as sub tabs. */
    LIBRARY("Library", Icons.Filled.PhotoLibrary),
    OUTPUT("Output", Icons.Filled.Gif),
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun EditorScreen(projectId: String, onBack: () -> Unit, onOpenOther: (String) -> Unit = {}, vm: EditorViewModel = viewModel()) {
    val ctx = LocalContext.current
    LaunchedEffect(projectId) { vm.load(projectId) }
    val broken by vm.broken.collectAsStateWithLifecycle()
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_STOP) { vm.saveAway(); vm.setAway(true) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_START) { vm.setAway(false) }
    var savesOpen by remember { mutableStateOf(false) }
    val gone by vm.deleted.collectAsStateWithLifecycle()
    if (savesOpen) vm.projectDir?.let { d ->
        com.subspace.stickerlab.ui.home.SavesDialog(d, onKeep = vm::keepSave, onBack = vm::goBackTo, onCopied = onOpenOther, deleted = gone.filter { x -> x.elements.any { vm.ui.value.doc.element(it.id) == null } }, onPutBack = vm::putBack) { savesOpen = false }
    }
    broken?.let { BrokenProjectDialog(it.version, onCopy = { vm.openRepaired(onOpenOther) }, onClose = onBack) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    // changing every playback tick: read only where shown (see [LiveScope]), so a tick does not rebuild the whole editor
    val frameState = vm.frame.collectAsStateWithLifecycle()
    val frameDebugState = vm.frameDebug.collectAsStateWithLifecycle()
    val source by vm.sourceImage.collectAsStateWithLifecycle()
    // read only by the node editor (its pictures change without rebuilding the screen)
    val nodeThumbs = vm.nodeThumbs.collectAsStateWithLifecycle()
    val outRanges = vm.outRanges.collectAsStateWithLifecycle()
    val indexState = vm.index.collectAsStateWithLifecycle()
    val cachedState = vm.cachedFrames.collectAsStateWithLifecycle()
    val buffering = vm.buffering.collectAsStateWithLifecycle()
    val playing by vm.playing.collectAsStateWithLifecycle()
    val renderingState = vm.rendering.collectAsStateWithLifecycle()
    val prefs by vm.appPrefs.settings.collectAsStateWithLifecycle()
    val perfState = vm.perf.collectAsStateWithLifecycle()
    val prefabs by vm.prefabRepo.prefabs.collectAsStateWithLifecycle()
    val overlayState = vm.overlay.collectAsStateWithLifecycle()
    val imageThumbs by vm.imageThumbs.collectAsStateWithLifecycle()
    val slots by vm.clipboard.slots.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    // starts on the hierarchy (Layers)
    var tab by remember { mutableStateOf(EditorTab.LAYERS) }
    /** Library tab: 0 = Media, 1 = Anchors, 2 = Inputs, 3 = Prefabs. */
    var resourceTab by rememberSaveable { mutableStateOf(0) }
    /** Layers tab's view: 0 = Hierarchy, 1 = Depth, 2 = Timeline. */
    var layersMode by rememberSaveable { mutableIntStateOf(0) }
    /** Element tab's view ([ELEMENT_RENDERING]…). */
    var elementPage by rememberSaveable { mutableIntStateOf(ELEMENT_RENDERING) }
    // a particle system's own settings: the part of them shown
    var particlePage by rememberSaveable { mutableIntStateOf(0) }
    // the Depth view previews through the camera (depth only shows there); leaving it, the view is as it was left
    val depthView = tab == EditorTab.LAYERS && layersMode == 1
    var wasDepthView by remember { mutableStateOf(false) }
    LaunchedEffect(depthView, ui.loaded) {
        if (ui.loaded && depthView) vm.lookThroughCamera(true) else if (wasDepthView) vm.keptCameraView()
        wasDepthView = depthView
    }
    var propPath by remember { mutableStateOf<String?>(null) }
    // the small menu of a setting and where it was tapped
    var smallProp by remember { mutableStateOf<Pair<String, androidx.compose.ui.unit.IntRect>?>(null) }
    var nodeEdit by remember { mutableStateOf<Pair<String, String>?>(null) }
    /** Where the node editor's top is (root px) while it is open: a locked preview fits above it. */
    var nodeEditorTop by remember { mutableStateOf<Float?>(null) }
    // landscape: the preview on the left, all panels on the right (the node editor too: it covers nothing of the preview)
    val landscape = isLandscape(prefs.screenLayout)
    val nodePanelTop = nodeEditorTop.takeIf { !landscape }
    var saveNodes by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(nodeEdit) { vm.setNodeFocus(nodeEdit) }
    var addEffectOpen by remember { mutableStateOf(false) }
    var variantsOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    /** The add-effect menu was opened from an Effects node: it adds there. */
    var fxStack by remember { mutableStateOf<StackTarget?>(null) }
    var addMotionOpen by remember { mutableStateOf(false) }
    // set: the add-motion menu adds to a Motions node (not the image)
    var moStack by remember { mutableStateOf<MotionStackReq?>(null) }
    // the motion being tried in that stack
    var moTried by remember { mutableStateOf<String?>(null) }
    // the add-motion menu closes: the tried motion kept ([keep]) or taken out again
    fun closeMotions(keep: Boolean) {
        val r = moStack
        if (r != null) moTried?.let { if (keep) r.onKeep(it) else r.onUntry(it) }
        else if (keep) vm.keepTry() else vm.discardTry()
        addMotionOpen = false; moStack = null; moTried = null
    }
    /** The motion whose speed curve is being built (null = closed). */
    var curveFor by remember { mutableStateOf<String?>(null) }
    /** The angle the rotation panel edits (null = closed). */
    var rotatePath by remember { mutableStateOf<String?>(null) }
    // preview: helper drawings shown (eye button; hold it for the parts and the elements), view unlocked (zoom / pan)
    var eyeMenu by remember { mutableStateOf(false) }
    // performance mode: the effects open in the Effects tab are still drawn
    com.subspace.stickerlab.ui.common.Folds.Init()
    val openEffects = if (tab == EditorTab.EFFECTS) ui.selected?.let { el ->
        el.mods.filter { com.subspace.stickerlab.ui.common.Folds.isOpen("fx/${el.id}/${it.id}", false) }.map { it.id }.toSet()
    }.orEmpty() else emptySet()
    LaunchedEffect(openEffects) { vm.setOpenEffects(openEffects) }
    /** The Texture whose drawing is open in the Texture Editor. */
    var textureEditor by rememberSaveable { mutableStateOf<String?>(null) }
    // (the lock for all projects, the view's place for each)
    val viewUnlocked = prefs.viewUnlocked
    val setViewUnlocked = { on: Boolean -> vm.appPrefs.update { it.copy(viewUnlocked = on) } }
    // name of an element picked in the mini hierarchy, shown for a moment over the preview
    var pickedName by remember { mutableStateOf<String?>(null) }
    var pickedTick by remember { mutableStateOf(0) }
    LaunchedEffect(pickedTick) { if (pickedName != null) { kotlinx.coroutines.delay(3000); pickedName = null } }
    val viewStore = remember { ViewStore(ctx) }
    var previewView by remember(projectId) { mutableStateOf(viewStore.of(projectId)) }
    LaunchedEffect(previewView) { kotlinx.coroutines.delay(300); viewStore.keep(projectId, previewView) }
    // (closed right after moving it)
    val viewNow by rememberUpdatedState(previewView)
    androidx.compose.runtime.DisposableEffect(projectId) { onDispose { viewStore.keep(projectId, viewNow) } }
    val addGallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.addImage(uri) }
    val addFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.addImage(uri) }
    // Media: import a picture, then hand it on (a global value, an image's picture)
    var mediaThen by remember { mutableStateOf<((String) -> Unit)?>(null) }
    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.importMedia(uri, mediaThen)
        mediaThen = null
    }
    val mediaFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importMedia(uri, mediaThen)
        mediaThen = null
    }
    // where the picture comes from: the gallery or any file (Files, Drive, other apps)
    var mediaAsk by remember { mutableStateOf(false) }
    val importMedia: MediaImporter = { then ->
        mediaThen = then
        mediaAsk = true
    }
    if (mediaAsk) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { mediaAsk = false; mediaThen = null },
            title = { Text("Add media") },
            text = { Text("Pick a picture from the gallery, or any image file from the file system.") },
            confirmButton = {
                TextButton(onClick = { mediaAsk = false; mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Gallery") }
            },
            dismissButton = {
                TextButton(onClick = { mediaAsk = false; mediaFiles.launch(arrayOf("image/*")) }) { Text("Files") }
            },
        )
    }
    var saveDialog by remember { mutableStateOf(false) }
    var duplicating by remember { mutableStateOf(false) }
    /** Save dialog: GIF, animated WebP or MP4, and how many loops the video plays. */
    var exportFormat by rememberSaveable { mutableStateOf(ExportFormat.GIF) }
    val exportVideo = exportFormat.video
    var videoLoops by remember(ui.doc.output.frames, ui.doc.output.fps) { mutableStateOf(com.subspace.stickerlab.anim.VideoExport.autoLoops(ui.doc)) }
    var savePresetDialog by remember { mutableStateOf(false) }
    val doc = ui.doc

    // color picker (hovering panel) and the eyedropper (tap the image)
    var colorReq by remember { mutableStateOf<ColorRequest?>(null) }
    var colorCur by remember { mutableIntStateOf(0) }
    var eyedrop by remember { mutableStateOf<ColorRequest?>(null) }
    fun openColor(r: ColorRequest) {
        // (between the colors of an effect being tried: no undo step until it is kept)
        if (colorReq != null && colorReq !== r && r.siblings == null) vm.commit()
        colorCur = r.original; colorReq = r; eyedrop = null
    }
    fun cancelColor() { colorReq?.let { it.apply(it.original, true) }; colorReq = null; eyedrop = null }

    fun request(title: String, current: Int, swatches: List<Color>, path: String? = null, alpha: Boolean = true, set: (AnimDoc, Int) -> AnimDoc) =
        ColorRequest(title, current, swatches.map { it.toArgb() }, path, alpha = alpha) { c, final ->
            vm.update { set(it, c) }
            if (final) vm.commit()
        }
    val selId = ui.selected?.id
    /** The color picker for any color with a property path. */
    val openPathColor: ColorOpener = { title, path, swatches ->
        openColor(request(title, Props.color(doc, path) ?: -1, swatches, path) { d, c -> Props.setColor(d, path, c) })
    }
    /** The bubbles of the colors that go with [r]'s (live: in their colors now). */
    fun siblingsOf(r: ColorRequest): List<com.subspace.stickerlab.ui.common.ColorSibling> {
        r.siblings?.let { return it() }
        val path = r.path ?: return emptyList()
        val group = Props.colorGroup(doc, path)
        if (group.size < 2) return emptyList()
        val marks = Props.colorMarks(group.map { it.second })
        // the owner's name in the title, then the color's
        val owner = r.title.substringBeforeLast(" › ", "").ifEmpty { null }
        return group.mapIndexed { i, (p, name) ->
            com.subspace.stickerlab.ui.common.ColorSibling(marks[i], name, Props.color(doc, p) ?: -1, p == path) {
                openPathColor(owner?.let { "$it › $name" } ?: name, p, r.swatches.map { Color(it) })
            }
        }
    }
    val matteRequest = { request("Edge / background color", doc.output.matteArgb, MATTE_COLORS, alpha = false) { d, c -> d.copy(output = d.output.copy(matteArgb = c)) } }
    val customBgRequest = {
        ColorRequest("Preview background", prefs.customBackgroundArgb, listOf(0xFF7E57C2.toInt(), 0xFF26A69A.toInt()), alpha = false) { c, _ ->
            vm.appPrefs.update { it.copy(customBackgroundArgb = c, background = com.subspace.stickerlab.data.PreviewBackground.CUSTOM) }
        }
    }

    LaunchedEffect(ui.message) { ui.message?.let { snackbar.showSnackbar(it); vm.clearMessage() } }
    LaunchedEffect(ui.shareUri) {
        ui.shareUri?.let { uri ->
            val send = Intent(Intent.ACTION_SEND).apply {
                type = ctx.contentResolver.getType(uri) ?: "image/gif"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(send, "Share"))
            vm.clearShare()
        }
    }
    // bone tool: where the frame and the trash are on screen, the joint being dragged out of the box
    var frameRoot by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var trashRoot by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var trashHot by remember { mutableStateOf(false) }
    var jointGhost by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
    var previewRoot by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var previewBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var screenBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    // the bottom panel under the preview (tab bar and the panel itself, as tall as set in the settings)
    val bottomHeight = with(density) { (screenBounds.bottom - previewBounds.bottom).coerceAtLeast(0f).toDp() }
    // under the timeline (the bone panel leaves the timeline free, so play / scrub still work while drawing bones)
    var timelineBottom by remember { mutableStateOf(0f) }
    val belowTimeline = with(density) { (screenBounds.bottom - timelineBottom).coerceAtLeast(0f).toDp() }
    // the add menus, the settings and the node editor dock right under the timeline
    val dockHeight = belowTimeline.takeIf { !landscape && timelineBottom > 0f && it > 0.dp }
    // the add-effect / add-motion menus: under the timeline (landscape: the whole right side)
    val addMenuHeight = if (landscape) with(density) { screenBounds.height.toDp() }.takeIf { it > 0.dp } else dockHeight
    // the bottom panel, the add menus and the settings are one height: dragging any of them sizes all (landscape: as tall as the screen)
    val mostPanel = AppSettings.maxPanelHeight(androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp)
    val dockOnHeight: ((androidx.compose.ui.unit.Dp) -> Unit)? = if (landscape) null else { h ->
        val to = (h.value.roundToInt() - TAB_ROW_H).coerceIn(ADD_MENU_MIN - TAB_ROW_H, maxOf(ADD_MENU_MIN - TAB_ROW_H, mostPanel))
        vm.appPrefs.update { it.copy(panelHeightDp = to) }
    }
    var settingsOpen by remember { mutableStateOf(false) }
    // the add menus' Test split: the preview in the upper half above the menu, the settings of what is tried under it
    // (kept for the next time, as its layout and its size)
    val testSplit = prefs.testSplit
    val setTestSplit = { on: Boolean -> vm.appPrefs.update { it.copy(testSplit = on) } }
    var fxPanelTop by remember { mutableStateOf<Float?>(null) }
    var moPanelTop by remember { mutableStateOf<Float?>(null) }
    val tryingNow by vm.trying.collectAsStateWithLifecycle()
    // where the open add menu (not one for a stack node) starts: the room above it is split
    val splitPanelTop = when {
        // (in the menu itself: the preview stays whole)
        !testSplit || prefs.testInMenu || ui.boneTool != null -> null
        // landscape: the menu is beside the preview, which is split all the way down
        landscape && (addEffectOpen || (addMotionOpen && moStack == null)) -> previewBounds.bottom
        addEffectOpen -> fxPanelTop
        addMotionOpen && moStack == null -> moPanelTop
        else -> null
    }?.takeIf { it > previewBounds.top + 120f }
    // its layout: false = the preview on top, the settings under it; true = the preview left, the settings right
    val testSide = prefs.testSide
    // the settings' share of that room, as dragged (each layout its own)
    val testShare = (if (testSide) prefs.testShareSide else prefs.testShareUnder).coerceIn(AppSettings.MIN_TEST_SHARE, AppSettings.MAX_TEST_SHARE)
    val splitMid = splitPanelTop?.let { previewBounds.top + (it - previewBounds.top) * (1f - testShare) }
    // the node side preview: the scene in the left half of the upper screen, the node's result in the right half
    val sidePreview by vm.sidePreview.collectAsStateWithLifecycle()
    val sideFrame by vm.sideFrame.collectAsStateWithLifecycle()
    val sideOn = sidePreview != null && nodeEdit != null && ui.boneTool == null
    // Layers › Depth: the layers as planes under (or beside) the scene
    val planesOn = tab == EditorTab.LAYERS && layersMode == 1 && prefs.depthPlanes && !sideOn && splitPanelTop == null && ui.boneTool == null
    // its layout: false = the scene left, the node right; true = the scene on top, the node under it
    val nodeStacked = prefs.nodeStacked
    val nodeRoomBottom = minOf(previewBounds.bottom, nodePanelTop ?: previewBounds.bottom)
    val nodeMid = previewBounds.top + (nodeRoomBottom - previewBounds.top) / 2f
    val sidePad = with(density) { (if (splitMid != null && testSide) previewBounds.width * testShare else 0f).toDp() }
    // the scene's canvas and the node's: halves of the preview, both fitted above the node editor
    val nodeHalfW = with(density) { (previewBounds.width / 2f).toDp() }
    val nodeTopH = with(density) { (nodeMid - previewBounds.top).coerceAtLeast(0f).toDp() }
    val nodeBottomH = with(density) { (previewBounds.bottom - nodeMid).coerceAtLeast(0f).toDp() }
    val splitPad = with(density) {
        (when {
            splitMid == null -> 0f
            testSide -> previewBounds.bottom - splitPanelTop
            else -> previewBounds.bottom - splitMid
        }).coerceAtLeast(0f).toDp()
    }
    var settingsTab by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(enabled = settingsOpen) { settingsOpen = false }
    BackHandler(enabled = ui.boneTool != null) { vm.closeBoneEditor() }
    BackHandler(enabled = ui.boneTool?.let { it.multi && it.picks } == true) { vm.setBoneTool { it.discardPicks() } }
    // the Bones tab only while the selected element has Bones
    val hasBones = ui.selected?.mods?.any { it.type == com.subspace.stickerlab.data.EffectType.BEND } == true
    val tabs = EditorTab.entries.filter { it != EditorTab.BONES || hasBones }
    LaunchedEffect(hasBones) { if (!hasBones && tab == EditorTab.BONES) tab = EditorTab.MOTION }
    // the effect whose settings are in the compact popup: its element and it
    var effectPopup by remember { mutableStateOf<Pair<String, String>?>(null) }
    // the same of a motion: its element and name
    var motionPopup by remember { mutableStateOf<Pair<String, String>?>(null) }
    /** The button it was opened from. */
    var effectPopupFrom by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    // several elements: back from one effect to all, then to one element
    BackHandler(enabled = ui.picked != null && ui.boneTool == null) { if (ui.fxOnly != null) vm.setFxOnly(null) else vm.pickSeveral(false) }
    BackHandler(enabled = effectPopup != null) { effectPopup = null }
    BackHandler(enabled = motionPopup != null) { motionPopup = null }
    BackHandler(enabled = curveFor != null) { curveFor = null }
    BackHandler(enabled = rotatePath != null) { vm.commit(); rotatePath = null }
    BackHandler(enabled = nodeEdit != null) { nodeEdit = null }
    BackHandler(enabled = eyedrop != null || colorReq != null || propPath != null || addEffectOpen || addMotionOpen || ui.placing != null) {
        when {
            eyedrop != null && colorReq == null -> eyedrop = null
            colorReq != null -> cancelColor()
            propPath != null -> propPath = null
            addEffectOpen -> { addEffectOpen = false; fxStack = null }
            addMotionOpen -> if (moStack != null) closeMotions(true) else addMotionOpen = false
            ui.placing != null -> vm.startPlacing(null)
        }
    }
    // from the frame debugger to an element's or an effect's own menu
    val debugJump: (DebugJump) -> Unit = { to ->
        vm.pickDebugStep(null)
        vm.select(to.elementId)
        val m = to.modId?.let { doc.element(to.elementId)?.mod(it) ?: doc.camera.mod(it) }
        if (m != null) com.subspace.stickerlab.ui.common.Folds.set("fx/${to.elementId}/${m.id}", true)
        tab = when { m == null -> EditorTab.ELEMENT; m.type == com.subspace.stickerlab.data.EffectType.BEND && hasBones -> EditorTab.BONES; else -> EditorTab.EFFECTS }
    }
    val propHost = remember(doc) {
        object : PropHost {
            override fun linked(path: String) = Links.into(doc, path) != null
            override fun open(path: String) { smallProp = null; propPath = path }
            override fun small(path: String, at: androidx.compose.ui.unit.IntRect) { smallProp = path to at }
            override fun input(path: String) = doc.globals.any { it.path == path }
            override fun driven(path: String) = doc.drivers.any { it.path == path && it.on }
            override fun rotate(path: String) { rotatePath = path }
            // (reads the playhead only for a value that has a curve: only those are drawn again with every frame)
            override fun output(path: String) = if (!driven(path)) null else com.subspace.stickerlab.data.Drivers.output(doc, path, indexState.value / doc.output.frames.coerceAtLeast(1).toFloat())
            override fun range(path: String) = doc.ranges.lastOrNull { it.path == path }?.let { minOf(it.min, it.max)..maxOf(it.max, it.min + 1e-3f) }
            override fun step(path: String) = doc.stepOf(path)?.takeIf { com.subspace.stickerlab.data.Variables.boundTo(doc, path) == null }
            override fun extras(path: String) = menuExtras(doc, path, vm)
            override fun clip(path: String): com.subspace.stickerlab.ui.common.ValueClip? {
                val slot = slotFor(path)?.takeIf { Props.exists(doc, path) } ?: return null
                val last = slots[slot]?.firstOrNull(); val from = Links.into(doc, path)
                val can = last != null && last.sourcePath.isNotEmpty() && last.sourcePath != path && Props.exists(doc, last.sourcePath) && Links.compatible(last.sourcePath, path)
                return com.subspace.stickerlab.ui.common.ValueClip(
                    last?.let { preview(it) }, { vm.copy(path) }, { last?.let { vm.paste(it, path) } }, if (can) ({ vm.linkFrom(last!!, path) }) else null, from?.let { l -> { vm.removeLink(l.id) } },
                )
            }
            override fun free(path: String) = path in doc.freeSlides || com.subspace.stickerlab.data.Variables.boundTo(doc, path)?.free == true
        }
    }

    // typing into a panel's field happens in a box right above the keyboard (it covers the panels)
    val typing = remember { com.subspace.stickerlab.ui.common.TypingHost() }
    // the particles' shapes and trails, for effects (their shape and trail settings open it)
    val shapeBrowser = remember { ShapeBrowser() }
    val popupTaps = remember { PopupTaps() }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalTextureEditor provides { id: String -> textureEditor = id },
        com.subspace.stickerlab.ui.common.LocalTypingHost provides typing,
        LocalShapeBrowser provides shapeBrowser,
        LocalPopupTaps provides popupTaps,
        LocalEffectTile provides vm::effectTile,
        LocalFxTileLook provides FxTileLook(prefs.fxNames, prefs.fxVariantCounts, vm.savedFx.collectAsStateWithLifecycle().value),
        // the blend menus stay under the picture (over the timeline is fine), wherever the node editor has pushed it
        com.subspace.stickerlab.ui.common.LocalMenuTop provides remember(landscape) {
            // (landscape: beside the picture, so as high as they like)
            { if (landscape) 0f else if (nodeEdit != null) minOf(previewBounds.bottom, nodeEditorTop ?: previewBounds.bottom) else previewBounds.bottom }
        },
        LocalLandscape provides landscape,
    ) {
    // clear of the camera cutout as well: at the side in landscape
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    // upright (and on the Bone Editor) across the screen; landscape: only over the preview, so the panel beside it is as tall as the screen
    val barOverPreview = landscape && ui.boneTool == null
    // EditorHeader: Editor Top Bar
    val editorHeader: @Composable (Boolean) -> Unit = { overPreview ->
        // over a narrow preview the (at most six) buttons are narrower, so all of them fit
        // the preview's buttons folded away: the Move tool and a menu of the others are here instead
        val folded = ui.boneTool == null && !prefs.previewToolsShown && !prefs.previewButtonsShown
        val room = windowWidthDp().dp - (if (overPreview) sidePanelWidth(prefs) else 0.dp)
        val button = when {
            folded -> Modifier.width(((room - 40.dp) / 8).coerceIn(28.dp, 48.dp))
            !overPreview -> Modifier
            else -> Modifier.width(((room - 16.dp) / 6).coerceIn(30.dp, 48.dp))
        }
        // (another color while a tap adds to a selection: elements, or bones and areas in the Bone Editor)
        val bar = com.subspace.stickerlab.ui.common.headerColor(ui.boneTool?.let { it.multi && it.picks } ?: (ui.picked != null))
        CenterAlignedTopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = bar, scrolledContainerColor = bar),
            windowInsets = if (overPreview) WindowInsets(0) else insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
            // low in landscape, where height is short
            expandedHeight = if (landscape) 44.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
            // undo / redo in the middle, away from back and save (as in StickerCreator)
            title = {
                Row(horizontalArrangement = Arrangement.spacedBy(if (folded) 0.dp else 4.dp)) {
                    // one switch for the buttons over the preview (transform tools and view buttons)
                    if (ui.boneTool == null) {
                        val shown = prefs.previewToolsShown || prefs.previewButtonsShown
                        IconButton(modifier = button, onClick = {
                            // hidden, no tool stays on unseen
                            if (shown && ui.placing?.kind?.isElement == true) vm.startPlacing(null)
                            vm.appPrefs.update { it.copy(previewToolsShown = !shown, previewButtonsShown = !shown) }
                        }) { Icon(if (shown) Icons.Filled.UnfoldLess else Icons.Filled.UnfoldMore, if (shown) "Hide the preview's buttons" else "Show the preview's buttons") }
                    }
                    if (folded) FoldedPreviewTools(
                        ui, vm, prefs, button, viewUnlocked, onUnlock = setViewUnlocked,
                        onFit = if (!previewView.isDefault) ({ previewView = PreviewView() }) else null,
                    )
                    IconButton(modifier = button, onClick = vm::undo, enabled = ui.canUndo) { Icon(Icons.AutoMirrored.Filled.Undo, "Undo") }
                    IconButton(modifier = button, onClick = vm::redo, enabled = ui.canRedo) { Icon(Icons.AutoMirrored.Filled.Redo, "Redo") }
                }
            },
            navigationIcon = {
                if (ui.boneTool != null) IconButton(modifier = button, onClick = vm::closeBoneEditor) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close the Bone Editor") }
                else IconButton(modifier = button, onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            },
            actions = {
                if (ui.boneTool != null) {
                    val boneEl = doc.element(ui.boneTool?.elementId)
                    // several bones / areas at once: on, then in its place a button that lets them all go
                    val several = ui.boneTool?.takeIf { it.multi && it.picks }
                    if (several != null) Box(button, contentAlignment = Alignment.Center) {
                        FilledTonalIconButton(onClick = { vm.setBoneTool { it.discardPicks() } }, Modifier.size(38.dp)) { Icon(Icons.Filled.Deselect, "Discard the selection") }
                    } else if (ui.boneTool?.picks == true) IconButton(modifier = button, onClick = { vm.setBoneTool { it.startMulti() } }) { Icon(Icons.Filled.Checklist, "Select several") }
                    Text(
                        several?.let { "${(if (it.mode == BoneMode.PARTS) it.parts else it.bones).size} selected" } ?: ("Bones: " + (boneEl?.name?.ifBlank { boneEl.kind.label } ?: "")), fontSize = 13.sp,
                        maxLines = 1, modifier = Modifier.widthIn(max = 120.dp).padding(start = if (several != null) 6.dp else 0.dp),
                    )
                    IconButton(modifier = button, onClick = vm::closeBoneEditor) { Icon(Icons.Filled.Check, "Done") }
                    return@CenterAlignedTopAppBar
                }
                if (ui.exporting) {
                    CircularProgressIndicator(Modifier.size(24.dp).padding(end = 4.dp))
                } else {
                    IconButton(modifier = button, onClick = { saveDialog = true }, enabled = ui.loaded) { Icon(Icons.Filled.Save, "Save GIF, video or this frame, or share") }
                }
                IconButton(modifier = button, onClick = { settingsOpen = !settingsOpen }) { Icon(Icons.Filled.Settings, "Settings") }
            },
        )
    }
    Scaffold(
        modifier = Modifier.closesPopups(popupTaps),
        contentWindowInsets = insets,
        topBar = { if (!barOverPreview) editorHeader(false) },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad).onGloballyPositioned { screenBounds = it.boundsInRoot() }) {
            if (ui.boneTool != null) LiveScope {
                BoneEditor(
                    ui, vm, prefs, frameState.value, overlayState.value, renderingState.value,
                    background = prefs.background, custom = Color(prefs.customBackgroundArgb), matte = Color(doc.output.matteArgb),
                )
            } else EditorPanes(
                landscape,
                panelHeight = prefs.panelHeightDp.coerceIn(AppSettings.MIN_PANEL_HEIGHT, AppSettings.maxPanelHeight(androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp)).dp,
                panelWidth = sidePanelWidth(prefs), modifier = Modifier.fillMaxSize(),
            ) {
                Box { if (barOverPreview) editorHeader(true) }
                // (the Test split pads the preview's bottom: the picture moves into the upper half; its bounds stay the whole box)
                Box(Modifier.fillMaxSize().onGloballyPositioned { previewRoot = it.positionInRoot(); previewBounds = it.boundsInRoot() }.padding(bottom = splitPad, end = sidePad)) {
                    LiveScope {
                        // a particle system's Emitter / Direction settings: their handles on the preview instead of the transform box
                        val emitterEdit = if (playing || ui.placing != null || ui.boneTool != null || eyedrop != null || tab != EditorTab.ELEMENT || elementPage != ELEMENT_OWN ||
                            ui.selected?.kind != com.subspace.stickerlab.data.ElementKind.PARTICLES) EmitterEdit.NONE
                        // (the arrow sets the direction and how far they fly)
                        else when (ParticlePage.entries.getOrNull(particlePage)?.let { it.groups.getOrNull(it.group) }) { "Emitter" -> EmitterEdit.SIZE; "Direction", "Distance" -> EmitterEdit.DIRECTION; else -> EmitterEdit.NONE }
                        PreviewCanvas(
                            // Layers › Debug: the frame debugger's picture (drawn up to the picked element / effect)
                            frame = (if (tab == EditorTab.LAYERS && layersMode == 3) frameDebugState.value?.image else null) ?: frameState.value, source = source, eyedrop = eyedrop != null,
                            background = prefs.background, custom = Color(prefs.customBackgroundArgb), matte = Color(doc.output.matteArgb),
                            overlay = shownOverlay(overlayState.value, prefs, ui.placing != null, bones = tab == EditorTab.BONES), placing = ui.placing != null && ui.boneTool == null && ui.placing?.kind != Placing.Kind.ELEMENT_FREE,
                            freeTransform = ui.boneTool == null && ui.placing?.kind == Placing.Kind.ELEMENT_FREE,
                            // the default way to transform: while paused and nothing else uses the touch
                            boxOn = prefs.transformBox && emitterEdit == EmitterEdit.NONE && !playing && ui.placing == null && ui.boneTool == null && eyedrop == null && tab != EditorTab.BONES,
                            onBox = vm::boxTransform, emitter = emitterEdit, onEmitter = vm::emitterDrag,
                            onFree = { dx, dy, z, r, final -> vm.freeTransform(dx, dy, z, r, final) },
                            boneActive = ui.boneTool != null,
                            onBones = { ev, nx, ny ->
                                val root = androidx.compose.ui.geometry.Offset(frameRoot.left + nx * frameRoot.width, frameRoot.top + ny * frameRoot.height)
                                val overTrash = vm.boneDragging && trashRoot.contains(root)
                                trashHot = overTrash && ev != BoneEvent.UP && ev != BoneEvent.CANCEL
                                if (ev == BoneEvent.UP && overTrash) vm.boneDropOnTrash() else vm.boneGesture(ev, nx, ny)
                            },
                            onFrameRect = { frameRoot = it },
                            showBones = bonesShown(prefs, tab == EditorTab.BONES),
                            unlocked = viewUnlocked || ui.boneTool != null, view = previewView, onView = { previewView = it },
                            modifier = when {
                                planesOn && prefs.depthPlanesSide -> Modifier.padding(end = nodeHalfW)
                                planesOn -> Modifier.padding(bottom = with(density) { (previewBounds.height / 2f).toDp() })
                                !sideOn -> Modifier
                                nodeStacked -> Modifier.padding(bottom = nodeBottomH)
                                else -> Modifier.padding(end = nodeHalfW)
                            },
                            coverBottom = nodePanelTop?.takeIf { nodeEdit != null && !(sideOn && nodeStacked) }?.let { top -> (previewBounds.bottom - top).coerceAtLeast(0f) } ?: 0f,
                            onPlace = { x, y, final -> vm.placeAt(x, y, final) },
                            onTap = { vm.setPlaying(!vm.playing.value) },
                            boneTap = tab == EditorTab.BONES && overlayState.value.boneSystem?.bones?.isNotEmpty() == true,
                            onBoneTap = { nx, ny ->
                                val el = ui.selected
                                val bones = overlayState.value.boneSystem?.bones.orEmpty().filter { it.id.isNotEmpty() }
                                // nearest bone within reach (frame units); empty room deselects
                                fun d(b: BoneMark): Float {
                                    val dx = b.x2 - b.x1; val dy = b.y2 - b.y1
                                    val l2 = dx * dx + dy * dy
                                    val t = if (l2 < 1e-9f) 0f else (((nx - b.x1) * dx + (ny - b.y1) * dy) / l2).coerceIn(0f, 1f)
                                    return kotlin.math.hypot(nx - (b.x1 + t * dx), ny - (b.y1 + t * dy))
                                }
                                val hit = bones.minByOrNull { d(it) }?.takeIf { d(it) < 0.05f }
                                if (el != null) vm.selectBone(el.id, hit?.id?.takeIf { it != ui.selectedBone })
                            },
                            onPick = { nx, ny ->
                                val r = eyedrop ?: return@PreviewCanvas
                                vm.sampleColor(nx, ny)?.let { r.sampled(it) }?.let { c ->
                                    eyedrop = null
                                    if (colorReq === r) { r.apply(c, false); colorCur = c } else r.apply(c, true)
                                }
                            },
                        )
                    }
                    if (planesOn) LayerPlanesPane(
                        ui, vm, !prefs.depthPlanesSide, { vm.appPrefs.update { it.copy(depthPlanesSide = !it.depthPlanesSide) } }, { vm.appPrefs.update { it.copy(depthPlanes = false) } },
                        if (prefs.depthPlanesSide) Modifier.fillMaxSize().padding(start = nodeHalfW)
                        else Modifier.fillMaxSize().padding(top = with(density) { (previewBounds.height / 2f).toDp() }),
                    )
                    // the split preview: the node's result where the scene would be, the same view (zoom, pan) and fit
                    if (sideOn) LiveScope {
                        val coverSide = nodePanelTop?.let { top -> (previewBounds.bottom - top).coerceAtLeast(0f) } ?: 0f
                        Box(if (nodeStacked) Modifier.fillMaxSize().padding(top = nodeTopH) else Modifier.fillMaxSize().padding(start = nodeHalfW)) {
                            PreviewCanvas(
                                frame = sideFrame, source = null, eyedrop = false,
                                background = prefs.background, custom = Color(prefs.customBackgroundArgb), matte = Color(doc.output.matteArgb),
                                onTap = { vm.setPlaying(!vm.playing.value) }, onPick = { _, _ -> },
                                unlocked = viewUnlocked, view = previewView, onView = { previewView = it },
                                coverBottom = coverSide,
                            )
                            // a thin line between the halves, the node's name, the layout switch and ✕
                            Box(
                                if (nodeStacked) Modifier.align(Alignment.TopCenter).fillMaxWidth().height(1.dp).background(Color(0xFFB69DF8).copy(alpha = 0.6f))
                                else Modifier.align(Alignment.CenterStart).fillMaxHeight().width(1.dp).background(Color(0xFFB69DF8).copy(alpha = 0.6f)),
                            )
                            val node = sidePreview?.let { p -> doc.element(p.elId)?.mods?.firstOrNull { it.id == p.modId }?.graph?.node(p.node) }
                            NodeSplitBar(node, sideFrame == null, nodeStacked, { vm.appPrefs.update { it.copy(nodeStacked = !it.nodeStacked) } }, { vm.appPrefs.update { it.copy(nodeSplit = false) }; vm.setSidePreview(null) }, Modifier.align(Alignment.TopStart).padding(4.dp))
                        }
                    }
                    val side = prefs.previewToolsSide
                    // ViewButtons, top right of the preview
                    val masked = vm.maskShown(ui) != null
                    LaunchedEffect(masked, ui.maskView) { if (!masked) vm.hideMask() }
                    val previewViewButtons: @Composable () -> Unit = {
                        if (masked) ViewButton(Icons.Filled.ContentCut, "The preview shows a mask: back to the scene", true, onClick = { vm.hideMask() }, narrow = side)
                        if (!previewView.isDefault) {
                            ViewButton(Icons.Filled.CenterFocusStrong, "Fit the frame again", false, onClick = { previewView = PreviewView() }, narrow = side)
                        }
                        ViewButton(
                            if (viewUnlocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                            if (viewUnlocked) "View unlocked: pinch to zoom, drag to pan (tap to lock it there, hold to fit)" else "Unlock the view (zoom and pan)",
                            !viewUnlocked,
                            onClick = { setViewUnlocked(!viewUnlocked) },
                            onLongClick = { previewView = PreviewView() }, narrow = side,
                        )
                        // which helper drawings and elements show, one by one or all
                        Box {
                            val shown = com.subspace.stickerlab.data.OverlayPart.entries.any { overlayOn(prefs, it) }
                            ViewButton(
                                if (shown) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                "Show and hide helper drawings and elements", shown,
                                onClick = { eyeMenu = true }, narrow = side,
                            )
                            VisibilityMenu(eyeMenu, { eyeMenu = false }, ui, vm, prefs)
                        }
                        // performance mode: heavy effects skipped in the preview (except the ones open in the Effects tab);
                        // hold: the other preview speed switches
                        Box {
                            var perfMenu by remember { mutableStateOf(false) }
                            ViewButton(
                                Icons.Filled.Bolt,
                                if (prefs.performanceMode) "Performance mode on: heavy effects skipped in the preview (hold for more)" else "Performance mode: skip heavy effects in the preview (hold for more)",
                                prefs.performanceMode,
                                onClick = {
                                    val on = !prefs.performanceMode
                                    vm.appPrefs.update { it.copy(performanceMode = on) }
                                    vm.showMessage(if (on) "Performance mode: blurs and other heavy effects are skipped in the preview (not in the export). Open one in the Effects tab to see it." else "Performance mode off")
                                },
                                onLongClick = { perfMenu = true }, narrow = side,
                            )
                            androidx.compose.material3.DropdownMenu(perfMenu, { perfMenu = false }) {
                                @Composable
                                fun item(label: String, on: Boolean, flip: (com.subspace.stickerlab.data.AppSettings) -> com.subspace.stickerlab.data.AppSettings) =
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text(label, fontSize = 13.sp) },
                                        trailingIcon = { androidx.compose.material3.Switch(on, null, Modifier.scale(0.7f)) },
                                        // stays open: several can be switched in a row
                                        onClick = { vm.appPrefs.update(flip) },
                                    )
                                item("Performance mode", prefs.performanceMode) { it.copy(performanceMode = !it.performanceMode) }
                                item("Draft preview", prefs.draftPreview) { it.copy(draftPreview = !it.draftPreview) }
                                item("Performance overlay", prefs.showPerf) { it.copy(showPerf = !it.showPerf) }
                                item("Layer Pre Merging", prefs.combineAround) { it.copy(combineAround = !it.combineAround) }
                                item("Exact distortions", prefs.exactPreview) { it.copy(exactPreview = !it.exactPreview) }
                            }
                        }
                    }
                    // the buttons in the top corners: the transform tools (left) and the preview's buttons (right)
                    val toolsShown = prefs.previewToolsShown
                    val buttonsShown = prefs.previewButtonsShown
                    if (side) {
                        // (behind them only a fade out of the preview's edge, all the way down)
                        if (toolsShown) {
                            Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().width(EDGE_FADE).edgeFade(ButtonEdge.LEFT))
                            CompositionLocalProvider(LocalButtonEdge provides ButtonEdge.LEFT) { TransformViewButtons(ui, vm, prefs, Modifier.align(Alignment.TopStart).padding(vertical = 2.dp), vertical = true) }
                        }
                        if (buttonsShown) {
                            Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(EDGE_FADE).edgeFade(ButtonEdge.RIGHT))
                            CompositionLocalProvider(LocalButtonEdge provides ButtonEdge.RIGHT) {
                                Column(Modifier.align(Alignment.TopEnd).padding(vertical = 2.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.End) { previewViewButtons() }
                            }
                        }
                    } else CompositionLocalProvider(LocalButtonEdge provides ButtonEdge.TOP) { Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().then(if (toolsShown || buttonsShown) Modifier.edgeFade(ButtonEdge.TOP) else Modifier).padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (toolsShown) TransformViewButtons(ui, vm, prefs)
                        // (scrolls sideways where the preview is too narrow for all of them)
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                            if (buttonsShown) Row(Modifier.horizontalScroll(rememberScrollState())) { previewViewButtons() }
                        }
                    } }
                    if (prefs.showPerf) LiveScope { perfState.value?.let { PerfOverlay(it, Modifier.align(Alignment.TopStart).padding(start = if (side) 34.dp else 6.dp, top = if (side) 7.dp else 48.dp)) } }
                    pickedName?.let { n ->
                        Surface(
                            shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.65f), contentColor = Color.White,
                            modifier = Modifier.align(Alignment.TopStart).padding(start = if (side) 34.dp else 6.dp, top = if (side) 7.dp else 46.dp),
                        ) {
                            Text(n, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                    // loading, or a newer frame still being drawn (the older one stays on screen meanwhile)
                    LiveScope {
                        if (!ui.loaded || frameState.value == null || renderingState.value) {
                            // right of the transform bar (or of its corner button)
                            CircularProgressIndicator(Modifier.align(Alignment.TopStart).padding(start = if (side) 34.dp else if (toolsShown) 220.dp else 10.dp, top = if (side) 14.dp else 14.dp).size(20.dp), strokeWidth = 2.dp)
                        }
                    }
                    jointGhost?.let { g ->
                        Box(
                            Modifier.offset { IntOffset((g.x - previewRoot.x).roundToInt() - 30, (g.y - previewRoot.y).roundToInt() - 30) }
                                .size(20.dp).clip(CircleShape).background(Color.White).border(3.dp, Color(0xFFFFB300), CircleShape),
                        )
                    }
                    // the element transform tools show on their bar only; the others say what to tap here
                    if (ui.boneTool == null) ui.placing?.takeIf { !it.kind.isElement }?.let { pl ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp),
                        ) {
                            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.MyLocation, null, Modifier.size(18.dp))
                                Text(if (pl.kind == Placing.Kind.RECORD) "  ${pl.label}" else "  Tap / drag: ${pl.label}", fontSize = 13.sp, maxLines = 1)
                                TextButton(onClick = { vm.startPlacing(null) }) { Text("Done") }
                            }
                        }
                    }
                    if (eyedrop != null && colorReq == null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.inverseSurface,
                            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp),
                        ) {
                            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Colorize, null, Modifier.size(18.dp))
                                Text("  Tap the picture to pick a color", fontSize = 13.sp)
                                TextButton(onClick = { eyedrop = null }) { Text("Cancel") }
                            }
                        }
                    }
                }

                // timeline: play / pause, scrub through the frames
                LiveScope {
                    Timeline(
                        playing = playing, index = indexState.value, frames = doc.output.frames, cached = cachedState.value, buffering = buffering.value,
                        onPlay = vm::setPlaying, onSeek = vm::seek,
                        // a thin line in the layout; what takes the finger reaches further up, over the preview
                        modifier = Modifier.fillMaxWidth().onGloballyPositioned { timelineBottom = it.boundsInRoot().bottom }
                            .layout { measurable, constraints ->
                                val touch = TIMELINE_TOUCH.dp.roundToPx()
                                val visible = TIMELINE_H.dp.roundToPx()
                                val p = measurable.measure(constraints.copy(minHeight = touch, maxHeight = touch))
                                layout(p.width, visible) { p.place(0, visible - touch) }
                            }
                            .padding(horizontal = 6.dp),
                    )
                }
                // MainNavbar: Layers, Element, Motion, Bones, Motion, Effects, Library, Output. Icon tabs; tapping the open tab again switches its group off / on
                val mainNavbarTab: @Composable (EditorTab, Modifier) -> Unit = { t, size ->
                    val selected = tab == t
                    val groupOn = t.isOn?.invoke(ui) ?: true
                    // a group that is off is shown faded (only when it has something to switch)
                    // tap = open (again: on / off); hold = fold up every menu in it
                    Box(
                        size
                            // the picked one: a flat, slightly brighter fill
                            .then(if (selected) Modifier.background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)) else Modifier)
                            .alpha(if (groupOn || t.toggle == null) 1f else 0.4f)
                            .holdHint(t == tabs.first())
                            .combinedClickable(
                                onClick = {
                                    val tg = t.toggle
                                    if (selected && tg != null) vm.edit { d -> ui.several.map { it.id }.ifEmpty { listOf(ui.selected?.id) }.fold(d) { a, id -> tg(a, id, !groupOn) } } else tab = t
                                },
                                onLongClick = {
                                    tab = t
                                    com.subspace.stickerlab.ui.common.Folds.collapse(t.name)
                                    vm.showMessage("${t.label}: all menus folded up")
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        // its own color, picked or not (the picked one has its name and the line under it); a deeper shade on a light screen
                        val tint = tabPastel(t)?.let { c ->
                            if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) androidx.compose.ui.graphics.lerp(c, Color.Black, 0.5f) else c
                        } ?: MaterialTheme.colorScheme.onSurface
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(t.icon, t.label + if (groupOn) "" else " (off)", Modifier.size(20.dp), tint = tint)
                            if (selected) Text(
                                if (groupOn) t.label else "${t.label} off", fontSize = 8.sp, lineHeight = 9.sp, maxLines = 1, softWrap = false, color = tint,
                                textDecoration = if (groupOn) null else TextDecoration.LineThrough,
                            )
                        }
                    }
                }
                if (landscape) {
                    // a column at the screen's right edge
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        tabs.forEach { t -> mainNavbarTab(t, Modifier.weight(1f, fill = false).height(56.dp).fillMaxWidth()) }
                    }
                } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    // the grip: drag up / down for the bottom panel's height (as the node editor's)
                    Box(
                        Modifier.width(18.dp).height(TAB_ROW_H.dp).panelResize(vm.appPrefs),
                        contentAlignment = Alignment.Center,
                    ) { GripDots(MaterialTheme.colorScheme.onSurfaceVariant) }
                    PrimaryTabRow(
                        // the picked tab is filled instead
                        indicator = {},
                        selectedTabIndex = tabs.indexOf(tab).coerceAtLeast(0), modifier = Modifier.weight(1f),
                        // Layers and Element draw their own line, by their view switcher
                        divider = { if (tab != EditorTab.LAYERS && tab != EditorTab.ELEMENT) androidx.compose.material3.HorizontalDivider() },
                    ) {
                        val line = MaterialTheme.colorScheme.outlineVariant
                        // a tiny line between the tabs
                        tabs.forEach { t -> mainNavbarTab(t, Modifier.height(TAB_ROW_H.dp).fillMaxWidth().drawBehind { if (t != tabs.first()) tabDivider(line) }) }
                    }
                }
                Row(Modifier.fillMaxSize()) {
                // landscape: a thin line at the panel's left edge, dragged left / right for its width (what
                // takes the finger is wider than what it takes up)
                if (landscape) Box(Modifier.zIndex(1f).width(5.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Box(Modifier.requiredWidth(20.dp).fillMaxHeight().panelResize(vm.appPrefs), contentAlignment = Alignment.Center) {
                        Box(Modifier.width(1.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.7f)))
                    }
                }
                // a mini hierarchy beside the panel: pick elements without going to Layers
                if (tab != EditorTab.LAYERS && prefs.miniHierarchy) {
                    MiniHierarchy(
                        ui, vm, Modifier.width(96.dp).fillMaxHeight(),
                        onAddFromGallery = { addGallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onAddFromFiles = { addFiles.launch(arrayOf("image/*")) },
                    ) { el ->
                        pickedName = el.name.ifBlank { el.kind.label }; pickedTick++
                    }
                }
                // Tall hierarchy (Settings): in Layers › Hierarchy the rows scrolled past the panel's top
                // are drawn again above it, faded out toward the top: a picture only (drawn, never
                // laid out there), so taps on it reach the preview below
                val ghostOn = tab == EditorTab.LAYERS && layersMode == 0 && prefs.hierarchyTall && !landscape
                val panelScroll = key(tab, if (tab == EditorTab.ELEMENT) Triple(elementPage, particlePage, if (elementPage == ELEMENT_RENDERING) RenderPage.shown else ParticlePage.entries.getOrNull(particlePage)?.group) else 0) { rememberScrollState() }
                val listLayer = androidx.compose.ui.graphics.rememberGraphicsLayer()
                var ghostRoom by remember { mutableFloatStateOf(0f) }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                // the Element tab's views stay on top while the settings scroll
                if (tab == EditorTab.ELEMENT && ui.several.isEmpty()) ui.selected?.takeIf { it.kind != ElementKind.CAMERA }?.let { el ->
                    Column(Modifier.padding(horizontal = 12.dp).padding(top = 6.dp)) {
                        if (!landscape) androidx.compose.material3.HorizontalDivider(Modifier.padding(bottom = 5.dp))
                        val views = ElementViews.of(el, ui.doc)
                        ElementNavbar(views, ElementViews.shown(views, elementPage, particlePage), particlePage, { particlePage = it }) { v -> elementPage = v.page; v.particles?.let { particlePage = it.ordinal } }
                        if (landscape) androidx.compose.material3.HorizontalDivider()
                    }
                }
                com.subspace.stickerlab.ui.common.PackedColumn(
                    // fixed height: switching tabs never resizes the preview; longer tabs scroll
                    Modifier.weight(1f).fillMaxWidth()
                        .then(
                            if (!ghostOn) Modifier
                            else Modifier
                                // how far it is from the panel's top up to the top of the screen
                                .onGloballyPositioned { ghostRoom = it.positionInRoot().y - screenBounds.top }
                                .drawWithContent {
                                    drawContent()
                                    val h = ghostRoom
                                    val scrolled = panelScroll.value.toFloat()
                                    if (h > 1f && scrolled > 0f) {
                                        val area = androidx.compose.ui.geometry.Rect(0f, -h, size.width, 0f)
                                        clipRect(area.left, area.top, area.right, area.bottom) {
                                            drawContext.canvas.saveLayer(area, androidx.compose.ui.graphics.Paint())
                                            // the list as drawn in the panel, the part above its top
                                            translate(0f, -scrolled) { drawLayer(listLayer) }
                                            // faded: clear at the top of the screen, most visible at the panel
                                            drawRect(
                                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                                    0f to Color.Transparent, 0.6f to Color.Black.copy(alpha = 0.25f), 1f to Color.Black.copy(alpha = 0.6f),
                                                    startY = -h, endY = 0f,
                                                ),
                                                topLeft = area.topLeft, size = area.size,
                                                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                                            )
                                            drawContext.canvas.restore()
                                        }
                                    }
                                },
                        )
                        .verticalScroll(panelScroll)
                        // the whole list, recorded once for the panel and the faded copy above it
                        .then(if (!ghostOn) Modifier else Modifier.drawWithContent { listLayer.record { this@drawWithContent.drawContent() }; drawLayer(listLayer) })
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    CompositionLocalProvider(LocalPropHost provides propHost, LocalBlendPreviews provides vm) { ProvideNodeEditor({ nodeEdit = it }) {
                        // which element the tabs edit. The Element tab names it in the element's own view (the
                        // camera has no views: on top); the others only without the mini hierarchy beside them
                        val camera = ui.selected?.kind == ElementKind.CAMERA
                        if ((tab == EditorTab.ELEMENT && camera) || (!prefs.miniHierarchy && tab in listOf(EditorTab.MOTION, EditorTab.BONES, EditorTab.EFFECTS))) {
                            ui.selected?.let { sel -> ElementHeader(sel, doc, vm, countFx = tab == EditorTab.EFFECTS) }
                        }
                        com.subspace.stickerlab.ui.common.Folds.scope = tab.name
                        when (tab) {
                            EditorTab.LAYERS -> {
                                // the view switcher: under a tiny line, in landscape with the line under it
                                if (!landscape) androidx.compose.material3.HorizontalDivider(Modifier.padding(bottom = 5.dp))
                                EditorSubNavbar(listOf("Hierarchy", "Depth", "Timeline", "Debug"), layersMode) { layersMode = it }
                                if (landscape) androidx.compose.material3.HorizontalDivider(Modifier.padding(bottom = 4.dp))
                                when (layersMode) {
                                    1 -> DepthMenu(ui, vm)
                                    3 -> FrameDebugMenu(ui, vm, indexState, debugJump)
                                    2 -> TimelineMenu(ui, vm, indexState, slots, onTiming = { curveFor = it })
                                    else -> HierarchyMenu(
                                        ui, vm, imageThumbs, slots,
                                        onAddFromGallery = { addGallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                        onAddFromFiles = { addFiles.launch(arrayOf("image/*")) },
                                    ) {
                                        // the mini hierarchy beside the other tabs: on / off (an icon)
                                        // on: the accent's container with its icon color; off: no fill, a faded icon
                                        val miniOn = prefs.miniHierarchy
                                        Box(
                                            Modifier.size(34.dp).clip(RoundedCornerShape(17.dp))
                                                .background(if (miniOn) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                                .border(1.dp, if (miniOn) Color.Transparent else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(17.dp))
                                                .clickable { vm.appPrefs.update { it.copy(miniHierarchy = !miniOn) } },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                AppIcons.Hierarchy, if (miniOn) "Mini hierarchy on" else "Mini hierarchy off", Modifier.size(18.dp),
                                                tint = if (miniOn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            )
                                        }
                                    }
                                }
                            }
                            EditorTab.ELEMENT -> if (ui.several.isNotEmpty()) MultiTransformMenu(ui, vm) else if (ui.selected?.kind == ElementKind.CAMERA) {
                                Hint(
                                    "The Camera is the view of the export: it is not placed or drawn. Its motion (Motion tab) moves the " +
                                        "camera, so the scene moves the other way in the picture; its effects (Effects tab) work on the " +
                                        "finished picture. The camera button on its row in Layers previews through it; the eye switches it off.",
                                )
                                CameraMenu(ui, vm)
                            } else {
                                val el = ui.selected
                                val view = el?.let { ElementViews.shown(ElementViews.of(it, ui.doc), elementPage, particlePage) }
                                TransformMenu(ui, vm, onPlace = vm::startPlacing, onHooked = { tab = EditorTab.MOTION }, page = view?.page ?: elementPage, part = view?.render ?: RenderPage.TRANSFORM) {
                                    if (el != null) ElementHeader(el, doc, vm)
                                    ElementMenu(ui, vm, imageThumbs, openPathColor, onPlace = vm::startPlacing, onImport = importMedia, onTextureEditor = { textureEditor = it }, particles = ParticlePage.entries[particlePage])
                                }
                            }
                            EditorTab.MOTION -> MotionMenu(ui, vm, onPlace = vm::startPlacing, onTiming = { curveFor = it }, onAdd = { addMotionOpen = true }, onBones = { tab = EditorTab.BONES },
                                onPopup = { name, from -> ui.selected?.let { e -> effectPopupFrom = from; motionPopup = (e.id to name).takeIf { it != motionPopup } } })
                            EditorTab.BONES -> BoneMenu(ui, vm)
                            EditorTab.EFFECTS -> {
                                if (ui.several.isEmpty()) ColorAdjustSection(ui, vm)
                                EffectMenu(
                                    ui, vm, slots[ClipKind.EFFECT].orEmpty(),
                                    onAdd = { addEffectOpen = true }, onColor = openPathColor, onPlace = vm::startPlacing,
                                    onTiming = { curveFor = it },
                                    // (again on the same one: closed)
                                    onPopup = { id, from -> ui.selected?.let { e -> effectPopupFrom = from; effectPopup = (e.id to id).takeIf { it != effectPopup } } },
                                    onPopupOf = { e, id, from -> vm.select(e); effectPopupFrom = from; effectPopup = (e to id).takeIf { it != effectPopup } },
                                )
                            }
                            EditorTab.LIBRARY -> {
                                EditorSubNavbar(
                                    listOf("Globals", "Anchors", "Resources", "Prefabs"), resourceTab,
                                    looks = listOf(
                                        NavLook(Icons.Filled.Public, Color(0xFF29B6F6)), NavLook(Icons.Filled.Anchor, Color(0xFFFFB300)),
                                        NavLook(Icons.Filled.PermMedia, Color(0xFF66BB6A)), NavLook(Icons.Filled.Extension, Color(0xFFEC6BB0)),
                                    ),
                                ) { resourceTab = it }
                                when (resourceTab) {
                                    0 -> GlobalMenu(ui, vm, imageThumbs, openPathColor, importMedia)
                                    1 -> AnchorMenu(ui, vm, slots[ClipKind.ANCHOR].orEmpty(), onPlace = vm::startPlacing)
                                    2 -> MediaMenu(ui, vm, imageThumbs, importMedia)
                                    else -> PrefabMenu(
                                        prefabs,
                                        onOpen = vm::openPrefabMenu,
                                        onSave = { savePresetDialog = true },
                                        onSaveNodes = {
                                            val sel = ui.selected
                                            val nm = sel?.mods?.lastOrNull { it.type == com.subspace.stickerlab.data.EffectType.NODE_FX }
                                            if (sel == null || nm == null) vm.showMessage("Select an element with a Node effect (or save from the node editor)")
                                            else saveNodes = sel.id to nm.id
                                        },
                                    )
                                }
                            }
                            EditorTab.OUTPUT -> OutputMenu(
                                doc, vm, onMatte = { openColor(matteRequest()) },
                                onMakeDefault = {
                                    vm.appPrefs.update { it.copy(defaultOutput = doc.output) }
                                    vm.showMessage("New projects start with these output settings")
                                },
                                onDuplicate = { duplicating = true },
                            )
                        }
                        com.subspace.stickerlab.ui.common.Folds.scope = null
                    } }
                }
                }
                }
            }
            // a setting's small menu (tapped; held it is the panel)
            smallProp?.let { (path, at) -> androidx.compose.runtime.CompositionLocalProvider(LocalPropHost provides propHost) { VarPropertyPopup(path, at, doc, vm) { smallProp = null } } }
            // the small variant of an effect's property panel (its bar's …): under the panels that open from it
            effectPopup?.takeIf { ui.boneTool == null }?.let { (elId, modId) ->
                EffectPropertyPopup(
                    elId, modId, ui, vm, slots, landscape,
                    onOpenPanel = { propPath = Props.mod(elId, modId); effectPopup = null }, onClose = { effectPopup = null }, from = effectPopupFrom,
                )
            }
            motionPopup?.takeIf { ui.boneTool == null }?.let { (elId, name) ->
                MotionPropertyPopup(
                    elId, name, ui, vm, slots, landscape,
                    onOpenPanel = { propPath = Props.motionFx(elId, name); motionPopup = null }, onClose = { motionPopup = null }, from = effectPopupFrom,
                )
            }
            // where the panels hover: over the bottom, in landscape over the panels on the right
            val panelPlace = if (landscape) Modifier.align(Alignment.BottomEnd).width(sidePanelWidth(prefs)) else Modifier.align(Alignment.BottomCenter)
            HoverPanel(
                visible = rotatePath != null,
                onClose = { vm.commit(); rotatePath = null },
                modifier = panelPlace,
                header = { Text("Rotation: " + (rotatePath?.let { Props.label(doc, it) } ?: ""), fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1) },
            ) {
                rotatePath?.let { p -> RotationPanel(p, doc, vm) }
            }
            val curveEl = ui.selected
            HoverPanel(
                visible = curveFor != null && curveEl != null,
                onClose = { curveFor = null },
                modifier = panelPlace,
                header = {
                    val which = curveFor.orEmpty()
                    val name = when {
                        which.startsWith("fx:") -> curveEl?.mod(which.removePrefix("fx:"))?.title ?: "Effect"
                        which == "time" -> "Fake time"
                        which == "path" -> "Linear Path"
                        which == "recorded" -> "Recorded"
                        else -> com.subspace.stickerlab.data.MotionSpecs.spec(which)?.label ?: which
                    }
                    Text("Speed curve: $name", fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                },
            ) {
                val which = curveFor
                if (which != null && curveEl != null) {
                    LiveScope {
                        CurveEditor(
                            vm.curveOf(curveEl, which), vm.cyclesOf(curveEl, which), indexState.value / doc.output.frames.coerceAtLeast(1).toFloat(),
                            onChange = { c, live -> vm.setCurve(curveEl.id, which, c, live) },
                            onApplyAll = if (which == "time") null else ({
                                if (which.startsWith("fx:")) vm.curveForAllEffects(curveEl.id, vm.curveOf(curveEl, which))
                                else vm.curveForAll(curveEl.id, vm.curveOf(curveEl, which))
                            }),
                            applyAllLabel = if (which.startsWith("fx:")) "Use for all effects" else "Use for all motions",
                            onCopy = { vm.copyCurve(curveEl, which) },
                            onPaste = if (slots[com.subspace.stickerlab.data.ClipKind.CURVE].isNullOrEmpty()) null else ({ vm.pasteCurve(curveEl.id, which) }),
                            markers = if (which == "path") com.subspace.stickerlab.anim.SpecialMotion.pointTimes(curveEl.motion.path) else emptyList(),
                            path = if (which == "path") curveEl.motion.path else null,
                            keys = doc.markers,
                            onAddMarker = { vm.addMarker() }, onMarker = { id, on -> vm.updateMarker(id) { it.copy(on = on) } },
                        )
                    }
                }
            }
            // the add menus: items per row, a jump strip of the categories; hold = try (closing the menu keeps it on the element)
            val trying by vm.trying.collectAsStateWithLifecycle()
            val columnsSetter: (Int) -> Unit = { c -> vm.appPrefs.update { it.copy(pickerColumns = c) } }
            val fxNav = remember { PickerNav() }
            // the add-effect menu's tab (icons in its title row); a Background opens on its backgrounds
            val fxKind = ui.selected?.kind
            var fxTab by androidx.compose.runtime.saveable.rememberSaveable(fxKind == com.subspace.stickerlab.data.ElementKind.BACKGROUND) {
                androidx.compose.runtime.mutableIntStateOf(defaultFxTab(fxKind))
            }
            // the page picked in each tab's sub navbar (its kinds of effects); none = the tab's first
            val fxPages = remember { androidx.compose.runtime.mutableStateMapOf<Int, com.subspace.stickerlab.data.FxPage>() }
            // the tabs whose sub navbar has All picked (every page's categories at once)
            val fxAll = remember { androidx.compose.runtime.mutableStateMapOf<Int, Boolean>() }
            val moNav = remember { PickerNav() }
            // the add-motion menu's tab: the motions or the special ones (follow, aim, paths, bones)
            var moTab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(com.subspace.stickerlab.data.MotionTab.MOTIONS) }
            // the page picked in each motion tab's sub navbar, and the tabs with All picked
            val moPages = remember { androidx.compose.runtime.mutableStateMapOf<Int, com.subspace.stickerlab.data.MotionPage>() }
            val moAll = remember { androidx.compose.runtime.mutableStateMapOf<Int, Boolean>() }
            // search in the add-effect menu (the field under its title row), and the blend it adds effects with
            var fxQuery by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
            // a tile held: the menu shows all variants of this effect instead of the effects, and where the list was then
            var fxVariantsOf by remember { mutableStateOf<com.subspace.stickerlab.data.Effect?>(null) }
            var fxListAt by remember { mutableIntStateOf(0) }
            LaunchedEffect(addEffectOpen, fxQuery, ui.selected?.id) { fxVariantsOf = null }
            var moQuery by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
            // the search fields, opened from the menus' title rows (they stay while something is typed in)
            var fxSearch by remember { mutableStateOf(false) }
            var moSearch by remember { mutableStateOf(false) }
            LaunchedEffect(addEffectOpen) { if (!addEffectOpen) fxSearch = false }
            LaunchedEffect(addMotionOpen) { if (!addMotionOpen) moSearch = false }
            val fxBlend by vm.newFxBlend.collectAsStateWithLifecycle()
            // both add menus closed for a while (not just between two adds): their previews (one
            // strip per effect type, some 200 MB) are let go, and come back from the disk cache
            // the + of an effect card adds under it: only for that one add menu
            LaunchedEffect(addEffectOpen) { if (!addEffectOpen) vm.insertBelow = null }
            LaunchedEffect(addEffectOpen || addMotionOpen) {
                if (!addEffectOpen && !addMotionOpen) { kotlinx.coroutines.delay(20_000); vm.releaseMenuThumbs() }
            }
            // the node editor's values open the property panel, as the Effects tab's do
            androidx.compose.runtime.CompositionLocalProvider(LocalGrabRename provides { a, b -> vm.edit { d -> com.subspace.stickerlab.data.Grabs.rename(d, a, b) } }, LocalTriedStackFx provides trying?.second?.takeIf { it.startsWith("st:") }?.substringAfterLast('/'), LocalTriedStackMotion provides (if (addMotionOpen) moTried else null), LocalStackFxMenu provides { t -> vm.discardTry(); fxStack = t; addEffectOpen = true }, LocalStackMotionMenu provides { r -> vm.discardTry(); moStack = r; moTried = null; addMotionOpen = true }, LocalStackFxTools provides StackFxTools(vm) { indexState.value / doc.output.frames.coerceAtLeast(1).toFloat() }, LocalPropHost provides propHost, LocalBlendPreviews provides vm) { NodeEditorHost(
                doc, ui.selected?.id, onSave = { saveNodes = it },
                set = { _, mod, nm, live -> vm.editSel(live) { it.updateMod(mod) { nm } } },
                commit = vm::commit, onColor = openPathColor,
                open = nodeEdit, onOpen = { nodeEdit = it },
                modifier = panelPlace,
                dockHeight = dockHeight, dockResize = Modifier.panelResize(vm.appPrefs),
                thumbs = nodeThumbs, onThumbs = vm::requestNodeThumbs, onThumbsGone = { vm.releaseNodeThumbs(); vm.requestOutRanges("", "", null); nodeEditorTop = null },
                outRanges = outRanges, onOutRanges = vm::requestOutRanges,
                onPanelTop = { nodeEditorTop = it }, onPreviewOff = vm::nodePreviewOff,
                side = sidePreview?.let { Triple(it.elId, it.modId, it.node) },
                onSide = { t -> vm.setSidePreview(t?.let { EditorViewModel.SidePreview(it.first, it.second, it.third) }) },
            ) }
            // the settings of what is tried in the add menu itself, right of its list; [menuCols]: fewer tiles in a row, so they stay large enough
            val testMenuShare = prefs.testShareMenu.coerceIn(0.3f, 0.7f)
            val testInMenu = testSplit && prefs.testInMenu
            val menuCols = if (testInMenu) (prefs.pickerColumns * (1f - testMenuShare)).roundToInt().coerceAtLeast(2) else prefs.pickerColumns
            val nextTestPlace = { vm.appPrefs.update { if (it.testInMenu) it.copy(testInMenu = false, testSide = false) else if (it.testSide) it.copy(testInMenu = true) else it.copy(testSide = true) } }
            val menuSettings: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { row ->
                val wide by androidx.compose.runtime.rememberUpdatedState(with(density) { row.toPx() }.coerceAtLeast(1f))
                val want = remember { floatArrayOf(0f) }
                val now by androidx.compose.runtime.rememberUpdatedState(testMenuShare)
                TriedSettings(
                    ui, vm, tryingNow?.takeIf { (e, w) -> e == ui.selected?.id && (if (addEffectOpen) w.startsWith("fx:") || w.startsWith("st:") else w.startsWith("mo:")) },
                    Modifier.padding(start = 4.dp).width(row * testMenuShare).fillMaxHeight(), side = true,
                    grip = Modifier.gripDrag(androidx.compose.foundation.gestures.Orientation.Horizontal, onStart = { want[0] = now }) { d ->
                        want[0] -= d / wide
                        val to = want[0].coerceIn(0.3f, 0.7f)
                        vm.appPrefs.update { it.copy(testShareMenu = to) }
                    },
                    onLayout = nextTestPlace, onColor = { openColor(it) }, inMenu = true,
                )
            }
            // the add-motion menu: over the node editor (it also adds to a Motions node)
            HoverPanel(
                visible = addMotionOpen,
                onClose = { closeMotions(true) },
                onCancel = { closeMotions(false) },
                modifier = panelPlace.onGloballyPositioned { moPanelTop = it.boundsInRoot().top },
                // as tall as the bottom panel under the timeline: the timeline stays in sight
                height = addMenuHeight, onHeight = dockOnHeight,
                edge = if (landscape) Modifier.sidePanelResize(vm.appPrefs) else null,
                header = {
                    AddMenuGrip(if (moStack != null) "Add motion → Motions node" else "Add motion to ${ui.selected?.name ?: ""}", vm.appPrefs, Modifier.weight(1f))
                    MotionPartToggles(vm.newMotionParts.collectAsStateWithLifecycle().value) { p ->
                        vm.setNewMotionParts(p); moTried?.let { moStack?.onParts?.invoke(it, p) }
                    }
                    val searching = moSearch || moQuery.isNotEmpty()
                    MenuSearchButton(searching) { moSearch = !searching; moQuery = "" }
                    if (moStack == null) TestSplitButton(testSplit, setTestSplit)
                },
                scroll = moNav.scroll,
                side = { PickerStrip(moNav) },
                end = if (testInMenu && moStack == null) menuSettings else null,
                pageAt = if (moQuery.isNotBlank()) null else moTab * 100 + if (moAll[moTab] == true) 0 else com.subspace.stickerlab.data.MotionPage.of(moTab).indexOf(shownMotionPage(moTab, moPages[moTab])) + 1,
                // swipe sideways: the next / previous page of the sub navbar (not while searching)
                onSwipe = { dir ->
                    if (moQuery.isBlank()) {
                        val pages = com.subspace.stickerlab.data.MotionPage.of(moTab)
                        if (pages.size > 1) {
                            val (all, pg) = swipePage(pages, shownMotionPage(moTab, moPages[moTab]), moAll[moTab] == true, dir)
                            moAll[moTab] = all; moPages[moTab] = pg
                        }
                    }
                },
                bars = true,
                subHeader = {
                    if (moSearch || moQuery.isNotEmpty()) com.subspace.stickerlab.ui.common.MenuBar {
                        MenuSearchField(moQuery, { moQuery = it }, "Search motions", Modifier.weight(1f), focus = moSearch) { if (moQuery.isBlank()) { moQuery = ""; moSearch = false } }
                    }
                },
                contentHeader = {
                    // the tabs, then the sub navbar: the kinds of motions of the one shown (hidden while searching both tabs)
                    PickerListHeader(
                        moQuery.isNotBlank(), prefs.pickerColumns, columnsSetter,
                        favorite = (if (moStack != null) moTried else trying?.second?.takeIf { it.startsWith("mo:") }?.removePrefix("mo:"))?.let { com.subspace.stickerlab.data.Favorites.motion(it) },
                        onFavorite = vm::toggleFavorite, onFavoritesFirst = vm::toggleFavoritesFirst, tabs = { MotionTabIcons(moTab) { moTab = it } }) {
                        MotionPageBar(moTab, shownMotionPage(moTab, moPages[moTab]), all = moAll[moTab] == true, onAll = { moAll[moTab] = true }) {
                            moAll[moTab] = false; moPages[moTab] = it
                        }
                    }
                },
            ) {
                val moPreviews by vm.motionThumbs.collectAsStateWithLifecycle()
                LaunchedEffect(addMotionOpen, ui.selected?.id) { if (addMotionOpen) vm.requestMotionThumbs() }
                val stackReq = moStack
                val tried = if (stackReq != null) moTried else trying?.second?.takeIf { it.startsWith("mo:") }?.removePrefix("mo:")
                val added = stackReq?.added ?: ((ui.selected?.motion?.components()?.toSet() ?: emptySet()) - setOfNotNull(tried) +
                    (if (ui.selected?.mods?.any { it.type == com.subspace.stickerlab.data.EffectType.BEND } == true) setOf("bones") else emptySet()))
                androidx.compose.runtime.CompositionLocalProvider(LocalHoldMarks provides rememberHoldMarks(added)) {
                    LaunchedEffect(moTab, moQuery.isBlank(), moPages[moTab], moAll[moTab]) { moNav.scroll.scrollTo(0) }
                    AddMotionGrid(
                        moPreviews, added, if (stackReq == null) menuCols else prefs.pickerColumns, moNav, tried, moTab,
                        page = moPages[moTab], allPages = moAll[moTab] == true, query = moQuery,
                        hidden = if (stackReq != null) com.subspace.stickerlab.data.MoreMotionSpecs.SCENE_NAMES else com.subspace.stickerlab.data.MoreMotionSpecs.useless(ui.selected?.id == AnimDoc.CAMERA_ID),
                        onTry = if (stackReq == null) vm::tryMotion else { nm ->
                            if (nm in NodeMotion.NOT_IN_STACK) vm.showMessage("Motions that follow a target, paths and bones can't go in a Motions node.")
                            else if (nm !in stackReq.added && nm != moTried) { stackReq.onTry(moTried, nm, vm.newMotionParts.value); moTried = nm }
                        },
                    ) { n ->
                        when {
                            stackReq != null -> when {
                                n in NodeMotion.NOT_IN_STACK -> { vm.showMessage("Motions that follow a target, paths and bones can't go in a Motions node."); return@AddMotionGrid }
                                n in stackReq.added -> return@AddMotionGrid
                                else -> { if (n != moTried) { stackReq.onTry(moTried, n, vm.newMotionParts.value); moTried = n }; closeMotions(true); return@AddMotionGrid }
                            }
                            n == tried -> vm.keepTry()
                            n == "bones" -> { vm.discardTry(); vm.addBones() }
                            else -> { vm.discardTry(); vm.addMotion(n) }
                        }
                        addMotionOpen = false; moStack = null
                    }
                }
            }
            // the add-effect menu's columns, with the variants beside them (not while it shows nothing but variants)
            val fxCols = if (testInMenu && variantsOpen && fxVariantsOf == null && tryingNow != null) (menuCols - 1).coerceAtLeast(2) else menuCols
            // the variants of the effect being tried
            val variantStrip: (@Composable (androidx.compose.ui.unit.Dp) -> Unit)? = tryingNow?.takeIf { (e, w) -> variantsOpen && fxVariantsOf == null && e == ui.selected?.id && (w.startsWith("fx:") || w.startsWith("st:")) }?.let { t ->
                val tried = if (t.second.startsWith("fx:")) ui.doc.element(t.first)?.mods?.firstOrNull { it.id == t.second.removePrefix("fx:") } else vm.triedStackFx()
                tried?.let { m ->
                    { row ->
                        VariantStrip(vm, t.first, m, sideTileWidth(row, fxCols, if (testInMenu) row * testMenuShare + 4.dp else 0.dp), fxCols) { v ->
                            if (t.second.startsWith("st:")) vm.setTriedStackFx(com.subspace.stickerlab.data.FxVariants.apply(m, v)) else vm.applyVariant(t.first, m.id, v)
                        }
                    }
                }
            }
            // the add-effect menu: over the node editor (it also adds to an Effects node)
            androidx.compose.runtime.CompositionLocalProvider(LocalTightTiles provides true) { HoverPanel(
                visible = addEffectOpen,
                onClose = { vm.keepTry(); addEffectOpen = false; fxStack = null },
                onCancel = { vm.discardTry(); addEffectOpen = false; fxStack = null },
                modifier = panelPlace.onGloballyPositioned { fxPanelTop = it.boundsInRoot().top },
                // as tall as the bottom panel under the timeline: the timeline stays in sight
                height = addMenuHeight, onHeight = dockOnHeight,
                edge = if (landscape) Modifier.sidePanelResize(vm.appPrefs) else null,
                header = {
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f)) { val room = maxWidth; Row(verticalAlignment = Alignment.CenterVertically) {
                    // the main categories (dragged up / down the row sizes the panel, as the motion menu's title); one picked ends the search in all
                    FxTabRow(fxKind, fxTab, lit = fxQuery.isBlank(), most = room - FX_BAR_REST, Modifier.panelResize(vm.appPrefs, ADD_MENU_MIN - TAB_ROW_H)) { fxTab = it; fxQuery = ""; fxSearch = false; fxVariantsOf = null }
                    // with an effect being tried: its previews in every mode, as in the effects' own blend menus
                    androidx.compose.runtime.CompositionLocalProvider(LocalBlendPreviews provides vm) {
                        FxBlendButton(
                            fxBlend, tried = { modes -> trying?.let { vm.triedBlend(modes) } },
                            ownBlend = trying?.let { vm.triedEffectType() }?.let { com.subspace.stickerlab.data.EffectSpecs.spec(it).blend },
                            modifier = Modifier.weight(1f).padding(start = 6.dp),
                            onBlend = vm::setNewFxBlend,
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    val searching = fxSearch || fxQuery.isNotEmpty()
                    MenuSearchButton(searching) { fxSearch = !searching; fxQuery = "" }
                    TestSplitButton(testSplit, setTestSplit)
                    } }
                },
                scroll = fxNav.scroll,
                side = { PickerStrip(fxNav) },
                // down the right side: the variants of the effect being tried, then its settings
                end = if (testInMenu) ({ row -> variantStrip?.invoke(row); menuSettings(row) }) else variantStrip,
                pageAt = shownFxTab(fxTab, fxKind).let { t ->
                    if (fxVariantsOf != null) Int.MAX_VALUE else if (fxQuery.isNotBlank()) null else t * 100 + if (fxAll[t] == true) 0 else com.subspace.stickerlab.data.FxPage.of(t).indexOf(shownFxPage(t, fxPages[t])) + 1
                },
                // swipe sideways: the next / previous page of the sub navbar (not while searching)
                onSwipe = { dir ->
                    if (fxVariantsOf != null) { if (dir < 0) fxVariantsOf = null }
                    else if (fxQuery.isBlank()) {
                        val t = shownFxTab(fxTab, fxKind)
                        if (com.subspace.stickerlab.data.FxPage.of(t).size > 1) {
                            val (all, pg) = swipeFxPage(t, shownFxPage(t, fxPages[t]), fxAll[t] == true, dir)
                            fxAll[t] = all; fxPages[t] = pg
                        }
                    }
                },
                bars = true,
                subHeader = {
                    if (fxSearch || fxQuery.isNotEmpty()) com.subspace.stickerlab.ui.common.MenuBar {
                        MenuSearchField(fxQuery, { fxQuery = it }, "Search effects", Modifier.weight(1f), focus = fxSearch) { if (fxQuery.isBlank()) { fxQuery = ""; fxSearch = false } }
                    }
                },
                contentHeader = {
                    // the sub navbar: the kinds of effects of the category shown (hidden while searching every one)
                    PickerListHeader(
                        fxQuery.isNotBlank() && fxVariantsOf == null, prefs.pickerColumns, columnsSetter,
                        favorite = trying?.let { vm.triedBackground()?.let { i -> com.subspace.stickerlab.data.Favorites.bg(com.subspace.stickerlab.data.ScreenStyles.style(i)) } ?: vm.triedEffectType()?.let { t -> com.subspace.stickerlab.data.Favorites.fx(t) } },
                        onFavorite = vm::toggleFavorite, onFavoritesFirst = vm::toggleFavoritesFirst,
                        extra = if (fxVariantsOf != null) null else ({
                            AllVariantsButton(prefs.fxAllVariants) { vm.appPrefs.update { it.copy(fxAllVariants = !it.fxAllVariants) } }
                            Spacer(Modifier.width(2.dp))
                            VariantsButton(variantsOpen) { variantsOpen = !variantsOpen }
                        }),
                        looks = listOf(
                            TileToggle("Effect names", prefs.fxNames) { vm.appPrefs.update { it.copy(fxNames = !it.fxNames) } },
                            TileToggle("Number of variants", prefs.fxVariantCounts) { vm.appPrefs.update { it.copy(fxVariantCounts = !it.fxVariantCounts) } },
                        ),
                        tabs = { Spacer(Modifier.width(8.dp)) }) {
                        val t = shownFxTab(fxTab, fxKind)
                        fxVariantsOf?.let { VariantsBar(vm, it) { fxVariantsOf = null } } ?: FxPageBar(t, shownFxPage(t, fxPages[t]), all = fxAll[t] == true, onAll = { fxAll[t] = true }, arrow = false) { fxAll[t] = false; fxPages[t] = it }
                    }
                },
            ) {
                val fxPreviews by vm.effectThumbs.collectAsStateWithLifecycle()
                // a new tab or page starts at its top
                LaunchedEffect(fxTab, fxPages[shownFxTab(fxTab, fxKind)], fxAll[shownFxTab(fxTab, fxKind)]) { fxNav.scroll.scrollTo(0) }
                LaunchedEffect(addEffectOpen, ui.selected?.id) { if (addEffectOpen) vm.requestEffectThumbs() }
                val tried = trying?.let { vm.triedEffectType() }
                val bgPreviews by vm.bgThumbs.collectAsStateWithLifecycle()
                val triedBg = trying?.let { vm.triedBackground() }
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalHoldMarks provides rememberHoldMarks(shownFxTab(fxTab, fxKind), fxQuery.isNotBlank(), fxQuery, fxKind, fxVariantsOf?.id),
                ) {
                    // back from the variants: the list where it was
                    val showing = fxVariantsOf
                    LaunchedEffect(showing == null) {
                        if (showing != null) fxNav.scroll.scrollTo(0)
                        else if (fxListAt > 0) { val to = fxListAt; fxListAt = 0; androidx.compose.runtime.snapshotFlow { fxNav.scroll.maxValue }.let { f -> kotlinx.coroutines.withTimeoutOrNull(400) { f.collect { fxNav.scroll.scrollTo(to) } } } }
                    }
                    fun triedIsVariant() = prefs.fxAllVariants && vm.triedFx()?.let { com.subspace.stickerlab.data.VariantPlaces.isVariant(it, vm.savedFx.value) } == true
                    fun showVariants(m: com.subspace.stickerlab.data.Effect?) { if (m != null) { fxListAt = fxNav.scroll.value; fxVariantsOf = m } }
                    if (showing != null) VariantsPage(
                        vm, ui.selected?.id.orEmpty(), showing, tryingNow?.let { vm.triedFx() }, menuCols, fxNav,
                        onTry = { v -> vm.tryVariant(showing, v, fxStack) },
                        onKeep = { vm.keepTry(); addEffectOpen = false; fxStack = null },
                    ) else AddEffectGrid(
                    fxPreviews, ui.selected?.kind, if (variantStrip != null) fxCols else menuCols, fxNav, tried,
                    onTry = { t -> fxStack?.let { vm.tryStackEffect(it, t) } ?: vm.tryEffect(t) },
                    bgPreviews = bgPreviews, triedBg = triedBg, onTryBg = { i -> fxStack?.let { vm.tryStackBackground(it, i) } ?: vm.tryBackground(i) },
                    onPickBg = { i ->
                        val st = fxStack
                        if (i == triedBg && !triedIsVariant()) vm.keepTry() else { vm.discardTry(); if (st != null) vm.addStackBackground(st, i) else vm.addBackground(i) }
                        addEffectOpen = false; fxStack = null
                    },
                    onBackgrounds = vm::requestBgThumbs,
                    variants = if (!prefs.fxAllVariants) null else variantTiles(
                        vm, ui.selected?.id.orEmpty(), tryingNow?.let { vm.triedFx() },
                        onTry = { base, v -> (if (base.type == com.subspace.stickerlab.data.EffectType.BACKGROUND) base else vm.variantsBase(base.type, fxStack))?.let { vm.tryVariant(it, v, fxStack) } },
                        onKeep = { vm.keepTry(); addEffectOpen = false; fxStack = null },
                    ),
                    onVariants = { showVariants(vm.variantsBase(it, fxStack)) }, onBgVariants = { showVariants(vm.variantsBaseOf(it)) },
                    tab = shownFxTab(fxTab, fxKind),
                    page = fxPages[shownFxTab(fxTab, fxKind)],
                    allPages = fxAll[shownFxTab(fxTab, fxKind)] == true,
                    query = fxQuery,
                ) { type ->
                    val st = fxStack
                    if (type == tried && !triedIsVariant()) vm.keepTry() else { vm.discardTry(); if (st != null) vm.addStackEffect(st, type) else vm.addMod(type) }
                    addEffectOpen = false; fxStack = null
                } }
            } }
            BackHandler(enabled = addEffectOpen && fxVariantsOf != null && colorReq == null && eyedrop == null && propPath == null) { fxVariantsOf = null }
            // the Test split: the settings of what is tried, between the preview (upper half) and the add menu
            if (splitPanelTop != null && splitMid != null) {
                val gap = with(density) { 6.dp.toPx() }
                val top = if (testSide) previewBounds.top else splitMid
                val x = if (testSide) previewBounds.left + previewBounds.width * (1f - testShare) else previewBounds.left
                val w = if (testSide) previewBounds.width * testShare else previewBounds.width
                // its edge toward the preview is dragged: what the finger wants, not cut off, so it stays with it past an end
                val room = (if (testSide) previewBounds.width else splitPanelTop - previewBounds.top).coerceAtLeast(1f)
                val want = remember { floatArrayOf(0f) }
                val grip = Modifier.gripDrag(
                    if (testSide) androidx.compose.foundation.gestures.Orientation.Horizontal else androidx.compose.foundation.gestures.Orientation.Vertical,
                    onStart = { want[0] = testShare },
                ) { d ->
                    want[0] -= d / room
                    val to = want[0].coerceIn(AppSettings.MIN_TEST_SHARE, AppSettings.MAX_TEST_SHARE)
                    vm.appPrefs.update { if (testSide) it.copy(testShareSide = to) else it.copy(testShareUnder = to) }
                }
                TriedSettings(
                    ui, vm, tryingNow?.takeIf { (e, w) -> e == ui.selected?.id && (if (addEffectOpen) w.startsWith("fx:") || w.startsWith("st:") else w.startsWith("mo:")) },
                    Modifier.offset { IntOffset((x - screenBounds.left + gap).roundToInt(), (top - screenBounds.top + gap).roundToInt()) }
                        .size(with(density) { (w - 2 * gap).coerceAtLeast(0f).toDp() }, with(density) { (splitPanelTop - top - 2 * gap).coerceAtLeast(0f).toDp() }),
                    side = testSide, grip = grip, onLayout = nextTestPlace, onColor = { openColor(it) },
                )
            }
            // the menu of new particle systems (try, ✓ keeps, ✕ takes it out)
            run {
                val particlesOpen by vm.particleMenu.collectAsStateWithLifecycle()
                ParticleAddPanel(
                    vm, particlesOpen, prefs.pickerColumns, columnsSetter, panelPlace, height = addMenuHeight, onHeight = dockOnHeight,
                    edge = if (landscape) Modifier.sidePanelResize(vm.appPrefs) else null,
                )
                androidx.activity.compose.BackHandler(enabled = particlesOpen) { vm.closeParticleMenu(keep = false) }
            }
            // the frame debugger: the step picked, shown in the preview, and its details
            run {
                val step by vm.debugStep.collectAsStateWithLifecycle()
                val trace by vm.frameTrace.collectAsStateWithLifecycle()
                val on = step != null && tab == EditorTab.LAYERS && layersMode == 3
                LaunchedEffect(tab, layersMode) { if (tab != EditorTab.LAYERS || layersMode != 3) vm.pickDebugStep(null) }
                HoverPanel(
                    visible = on && trace != null, onClose = { vm.pickDebugStep(null) }, modifier = panelPlace, maxContentHeight = 240.dp,
                    header = { Text("Step ${step ?: ""}: " + (trace?.steps?.getOrNull((step ?: 0) - 1)?.let { nameOf(doc, it.from ?: it.row) } ?: ""), fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f)) },
                ) { trace?.let { t -> step?.let { DebugStepDetails(doc, t, it, DebugLook(prefs.debugHidden), vm, { v -> vm.debugView.value = v.ordinal }, debugJump) } } }
                BackHandler(enabled = on) { vm.pickDebugStep(null) }
            }
            // the menu of the prefabs of one kind (try, ✓ keeps, ✕ puts back)
            run {
                val prefabKind by vm.prefabMenu.collectAsStateWithLifecycle()
                PrefabAddPanel(
                    vm, prefabKind, prefs.pickerColumns, columnsSetter, panelPlace, height = addMenuHeight, onHeight = dockOnHeight,
                    edge = if (landscape) Modifier.sidePanelResize(vm.appPrefs) else null,
                )
                androidx.activity.compose.BackHandler(enabled = prefabKind != null) { vm.closePrefabMenu(keep = false) }
            }
            // the particle shape / trail texture menu (try, ✓ keeps, ✕ puts back)
            run {
                val shapeTab by vm.shapeMenu.collectAsStateWithLifecycle()
                ParticleShapePanel(
                    vm, ui.selected?.takeIf { it.kind == com.subspace.stickerlab.data.ElementKind.PARTICLES }, shapeTab != null, shapeTab ?: 0,
                    onTab = { vm.shapeMenuTab(it) }, columns = prefs.pickerColumns, onColumns = columnsSetter,
                    modifier = panelPlace, height = addMenuHeight, onHeight = dockOnHeight, edge = if (landscape) Modifier.sidePanelResize(vm.appPrefs) else null,
                )
            }
            ShapeBrowserPanel(
                shapeBrowser, prefs.pickerColumns, columnsSetter, panelPlace, height = addMenuHeight, onHeight = dockOnHeight,
                edge = if (landscape) Modifier.sidePanelResize(vm.appPrefs) else null, appPrefs = vm.appPrefs,
            )
            androidx.activity.compose.BackHandler(enabled = shapeBrowser.ask != null) { shapeBrowser.finish(false) }
            // over the node editor (opened from the top bar while it is open)
            val settingsEdge = if (landscape) Modifier.sidePanelResize(vm.appPrefs) else null
            Box(panelPlace) { com.subspace.stickerlab.ui.common.DeviceSize { dp -> HoverPanel(
                visible = settingsOpen,
                onClose = { settingsOpen = false },
                height = if (landscape) settingsHeight(prefs, true) else dockHeight?.times(dp),
                onHeight = dockOnHeight?.let { on -> { h -> on(h / dp) } } ?: { keepSettingsHeight(vm.appPrefs, true, it) },
                edge = settingsEdge,
                header = { SettingsHeader(settingsTab) },
                subHeader = { com.subspace.stickerlab.ui.home.SettingsTabs(settingsTab) { settingsTab = it } },
            ) {
                if (ui.loaded) androidx.compose.material3.FilledTonalButton(onClick = { settingsOpen = false; savesOpen = true }, modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                    Icon(Icons.Filled.History, null, Modifier.size(18.dp))
                    Text("Saves & deleted elements…", Modifier.padding(start = 8.dp))
                }
                SettingsContent(settingsTab, prefs, vm.appPrefs, matte = doc.output.matteArgb, onBackgroundColor = { openColor(customBgRequest()) })
            } } }
            HoverPanel(
                visible = propPath != null,
                onClose = { propPath = null },
                modifier = panelPlace,
                header = {
                    Text(
                        propPath?.let { Props.label(doc, it) } ?: "", fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        maxLines = 2, modifier = Modifier.weight(1f),
                    )
                    // (only of a value: the others show their links below)
                    propPath?.takeIf { Props.type(it) in VALUE_TYPES && Props.exists(doc, it) }?.let { LinkStatus(doc, it) }
                },
            ) {
                propPath?.let { p -> PropertyPanel(p, ui, vm, slots, onClose = { propPath = null }) }
            }
            colorReq?.let { r ->
                ColorPickerPanel(
                    r, colorCur,
                    onDismiss = { colorReq = null; eyedrop = null },
                    modifier = panelPlace,
                    // any color can be picked from the image (e.g. a Color key's key color)
                    eyedropper = eyedrop === r,
                    onEyedropper = { on -> eyedrop = if (on) r else null },
                    siblings = siblingsOf(r),
                )
            }
            com.subspace.stickerlab.ui.common.TypingBar(typing, Modifier.align(Alignment.BottomCenter))
            // messages at the top of the screen in a see-through box (nothing to tap: touches pass through)
            SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter).padding(horizontal = 16.dp, vertical = 6.dp)) { data ->
                Box(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.3f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        data.visuals.message, color = Color.White, fontSize = 12.sp, lineHeight = 15.sp,
                        style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, blurRadius = 3f)),
                    )
                }
            }
        }
    }
    // over everything, so the editor under it stays as it is
    textureEditor?.let { TextureEditorHost(it, ui, vm, prefs) { textureEditor = null } }
    }

    if (duplicating) DuplicateProjectDialog(ui.title, vm) { duplicating = false }
    if (saveDialog) {
        val o = doc.output
        val opaque = !o.transparent || (doc.backdrop.on && doc.backdrop.place == PatternPlace.BEHIND && doc.backdrop.opacity >= 1f)
        val images = doc.elements.count { it.isImage }; val systems = doc.elements.count { it.kind == com.subspace.stickerlab.data.ElementKind.PARTICLES }
        AlertDialog(
            onDismissRequest = { saveDialog = false },
            title = { Text(when (exportFormat) { ExportFormat.VIDEO -> "Save video (MP4)"; ExportFormat.WEBP -> "Save animated WebP"; ExportFormat.GIF -> "Save GIF" }) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    com.subspace.stickerlab.ui.common.SegmentedBar(ExportFormat.entries.map { it.label }, exportFormat.ordinal) { exportFormat = ExportFormat.entries[it] }
                    if (exportVideo) {
                        val edge = com.subspace.stickerlab.anim.VideoExport.edge(o.size)
                        Text("$edge × $edge px · %.0f fps · %d × the loop = %.1f s".format(o.fps, videoLoops, o.seconds * videoLoops))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Loops", modifier = Modifier.weight(1f))
                            IconButton(onClick = { videoLoops = (videoLoops - 1).coerceAtLeast(1) }, enabled = videoLoops > 1) { Icon(Icons.Filled.Remove, "Fewer") }
                            Text("$videoLoops")
                            IconButton(onClick = { videoLoops = (videoLoops + 1).coerceAtMost(30) }, enabled = videoLoops < 30) { Icon(Icons.Filled.Add, "More") }
                        }
                        Text(
                            "Video has no transparency: the background is the edge color (Output tab) where the scene has none.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else
                    Text("${o.size} × ${o.size} px · ${framesText(o)} frames · %.2f s · %.1f fps".format(o.seconds, o.fps))
                    if (exportFormat == ExportFormat.WEBP) {
                        val q = o.webpQuality
                        Text(if (q >= 100) "Quality: lossless" else "Quality: $q")
                        Box(Modifier.fillMaxWidth().height(38.dp)) {
                            FillSlider(
                                q.toFloat(), 10f..100f,
                                onChange = { v -> vm.update { d -> d.copy(output = d.output.copy(webpQuality = Math.round(v))) } },
                                onCommit = vm::commit, track = Tracks.Plain, modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Text(
                            "Full colors and soft transparency (no edge color needed). 100 = lossless (larger). " +
                                "Plays in browsers, Telegram, WhatsApp and most chat apps; some galleries show only the first frame.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "$images image(s)" + (if (systems > 0) " · $systems particle system(s)" else ""),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        when {
                            opaque -> "Background: filled"
                            exportFormat == ExportFormat.WEBP -> "Background: transparent"
                            else -> "Background: transparent (edges blended with the edge color)"
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Size, frames and colors: Output tab.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // the shown frame as a picture (the window stays, to share it), and the file saved last
                    androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val pads = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
                        androidx.compose.material3.OutlinedButton(vm::snapshotFrame, Modifier.weight(1f), enabled = ui.loaded && !ui.exporting && !ui.snapping, contentPadding = pads) {
                            if (ui.snapping) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Filled.PhotoCamera, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp)); Text("Save frame", fontSize = 13.sp, maxLines = 1)
                        }
                        val last = ui.exportedUri
                        androidx.compose.material3.OutlinedButton({
                            if (last != null) {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = ctx.contentResolver.getType(last) ?: "image/gif"
                                    putExtra(Intent.EXTRA_STREAM, last)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                ctx.startActivity(Intent.createChooser(send, "Share"))
                            }
                        }, Modifier.weight(1f), enabled = last != null && !ui.snapping, contentPadding = pads) {
                            Icon(Icons.Filled.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Share last", fontSize = 13.sp, maxLines = 1)
                        }
                    }
                    TextButton({ saveDialog = false; duplicating = true }, Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.ContentCopy, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Save project as duplicate…", fontSize = 13.sp, maxLines = 1)
                    }
                    // (the message about it is behind this window)
                    val before = remember { ui.exportedUri }
                    if (ui.exportedUri != before) Text(
                        "Frame saved in Pictures/${com.subspace.stickerlab.anim.GifExport.FRAMES_FOLDER}.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            confirmButton = {
                FilledTonalButton(onClick = { saveDialog = false; vm.export(share = false, format = exportFormat, loops = videoLoops) }) {
                    Icon(Icons.Filled.Save, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { saveDialog = false; vm.export(share = true, format = exportFormat, loops = videoLoops) }) {
                    Icon(Icons.Filled.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Share")
                }
            },
        )
    }
    ui.exportDone?.let { done ->
        val mime = ctx.contentResolver.getType(done.uri) ?: done.format.mime
        AlertDialog(
            onDismissRequest = vm::clearExportDone,
            icon = { Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(when (done.format) { ExportFormat.VIDEO -> "Video saved"; ExportFormat.WEBP -> "WebP saved"; ExportFormat.GIF -> "GIF saved" }) },
            text = { Text("In ${done.folder} (${done.kb} KB).") },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        val view = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(done.uri, mime)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { ctx.startActivity(view) }
                            .onFailure { vm.showMessage("No app to open ${if (done.video) "videos" else "this image"}") }
                    }) { Text("Open") }
                    TextButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = mime
                            putExtra(Intent.EXTRA_STREAM, done.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        ctx.startActivity(Intent.createChooser(send, "Share"))
                    }) { Text("Share") }
                    FilledTonalButton(onClick = vm::clearExportDone) { Text("OK") }
                }
            },
        )
    }
    if (ui.exporting) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(when (exportFormat) { ExportFormat.VIDEO -> "Making video…"; ExportFormat.WEBP -> "Making WebP…"; ExportFormat.GIF -> "Making GIF…" }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val vp = ui.videoProgress
                    if (vp != null) {
                        // rendering (the slow part, the loop once) and writing the video (fast for repeated loops) apart
                        Text("Rendering: frame ${vp.drawn} of ${vp.toDraw}", style = MaterialTheme.typography.bodySmall)
                        LinearProgressIndicator(progress = { vp.drawn / vp.toDraw.coerceAtLeast(1).toFloat() }, modifier = Modifier.fillMaxWidth())
                        Text("Writing video: frame ${vp.written} of ${vp.toWrite}", style = MaterialTheme.typography.bodySmall)
                        LinearProgressIndicator(progress = { vp.written / vp.toWrite.coerceAtLeast(1).toFloat() }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(progress = { ui.progress }, modifier = Modifier.fillMaxWidth())
                        val total = doc.output.frames * (if (exportVideo) videoLoops else 1)
                        Text("Frame ${(ui.progress * total).toInt()} of $total", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = vm::cancelExport, enabled = !ui.exportStopping) { Text(if (ui.exportStopping) "Stopping…" else "Cancel") } },
        )
    }
    saveNodes?.let { (el, mod) ->
        SaveNodesDialog(onSave = { name -> vm.saveNodePrefab(name, el, mod); saveNodes = null }, onDismiss = { saveNodes = null })
    }
    if (savePresetDialog) {
        var name by remember { mutableStateOf(ui.selected?.name.orEmpty()) }
        var whole by remember { mutableStateOf(ui.selected == null) }
        var saveBackdrop by remember { mutableStateOf(false) }
        var about by remember { mutableStateOf("") }
        var tags by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { savePresetDialog = false },
            title = { Text("Save as prefab") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ui.selected?.let { sel ->
                            FilterChip(!whole, { whole = false; saveBackdrop = false; name = sel.name }, label = { Text("${sel.name} + content", maxLines = 1) })
                        }
                        FilterChip(whole && !saveBackdrop, { whole = true; saveBackdrop = false; if (name.isBlank() || name == ui.selected?.name) name = ui.title }, label = { Text("Whole scene") })
                        FilterChip(saveBackdrop, { saveBackdrop = true; whole = true }, label = { Text("Panel look") })
                    }
                    Text(
                        if (saveBackdrop) "Saved under Backgrounds: the look of the selected (or first) Panel, its effects and color."
                        else if (whole) "Saved under Scenes: all elements, anchors, links and the backdrop."
                        else "Saved under " + when (ui.selected?.kind) {
                            com.subspace.stickerlab.data.ElementKind.FX_BUNDLE -> "FX Bundles"
                            com.subspace.stickerlab.data.ElementKind.PARTICLES -> "Particles"
                            else -> "Groups & Empties"
                        } + ": the element with everything inside it.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text("Images become placeholders: your image fills them when the prefab is used.", style = MaterialTheme.typography.bodySmall)
                    com.subspace.stickerlab.ui.common.SelectAllField(name, { name = it }, label = { Text("Name") })
                    PrefabNotes(about, { about = it }, tags, { tags = it }, prefabs) { if (name.isNotBlank()) { vm.savePrefab(name, whole, saveBackdrop, about.trim(), Prefab.tagsOf(tags)); savePresetDialog = false } }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = { vm.savePrefab(name, whole, saveBackdrop, about.trim(), Prefab.tagsOf(tags)); savePresetDialog = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { savePresetDialog = false }) { Text("Cancel") } },
        )
    }
}

/**
 * Its own recomposition scope: values read inside (the frame on screen, the frame number…, which
 * change every playback tick) only redraw [content], not the whole editor around it.
 */
@Composable
private fun LiveScope(content: @Composable () -> Unit) = content()

/** ElementHeader, the Element Top Bar: the element being edited, by name, with its rename button. [countFx]: how many effects are on, of all. */
@Composable
private fun ElementHeader(sel: com.subspace.stickerlab.data.Element, doc: AnimDoc, vm: EditorViewModel, countFx: Boolean = false) {
    // (Bones not counted: they have their own tab)
    val fx = if (countFx) sel.mods.filter { it.type != com.subspace.stickerlab.data.EffectType.BEND } else null
    var renaming by remember(sel.id) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Editing: ${sel.name.ifBlank { sel.kind.label }} (${sel.kind.label})" + (fx?.let { l -> "  (${l.count { it.on }}/${l.size})" } ?: "") +
                (doc.element(sel.linkedTo)?.let { s -> "  ⛓ ${s.name.ifBlank { s.kind.label }}" } ?: ""),
            fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp).weight(1f, fill = false),
        )
        if (sel.id != AnimDoc.CAMERA_ID) {
            Box(
                Modifier.padding(start = 2.dp).size(24.dp).clip(RoundedCornerShape(12.dp)).clickable { renaming = true },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Edit, "Rename", Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary) }
        }
    }
    if (renaming) {
        var name by remember { mutableStateOf(sel.name) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Name") },
            text = { com.subspace.stickerlab.ui.common.SelectAllField(name, { name = it }, open = true, onSubmit = { renaming = false; vm.rename(sel.id, name) }, placeholder = { Text(sel.kind.label) }) },
            confirmButton = { TextButton(onClick = { renaming = false; vm.rename(sel.id, name) }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
}

/** The tiny line left of a tab, rising from the bottom edge. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.tabDivider(color: Color) =
    drawLine(color, Offset(0f, size.height), Offset(0f, size.height * 0.4f), 1.dp.toPx())

/** The SubNavbar of a tab (Layers: Hierarchy, Depth…): its views as a row of tabs in the style of the main ones. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorSubNavbar(names: List<String>, selected: Int, looks: List<com.subspace.stickerlab.ui.common.NavLook>? = null, onSelect: (Int) -> Unit) {
    com.subspace.stickerlab.ui.common.SubNavbar(names, selected, Modifier.padding(bottom = 5.dp), looks = looks, onSelect = onSelect)
}

/**
 * Play / pause, the frames as a thin line to scrub along and the frame number. The line lies at the
 * bottom of [modifier]'s height, everything above it takes the finger too. Yellow parts of the line
 * are rendered already ([cached], one flag per frame).
 */
@Composable
private fun Timeline(
    playing: Boolean,
    index: Int,
    frames: Int,
    cached: BooleanArray,
    /** The Buffer passes run before frames can be cached: how far (0 to 1); -1 = none. */
    buffering: Float,
    onPlay: (Boolean) -> Unit,
    onSeek: (Int) -> Unit,
    modifier: Modifier,
) {
    val last = (frames - 1).coerceAtLeast(1)
    val seek by androidx.compose.runtime.rememberUpdatedState(onSeek)
    val accent = MaterialTheme.colorScheme.primary
    val rest = MaterialTheme.colorScheme.outlineVariant
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Box(
            Modifier.width(40.dp).fillMaxHeight().clickable(onClickLabel = if (playing) "Pause" else "Play") { onPlay(!playing) },
            contentAlignment = Alignment.BottomCenter,
        ) { Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pause" else "Play", Modifier.size(TIMELINE_H.dp)) }
        Canvas(
            Modifier.weight(1f).fillMaxHeight().padding(horizontal = 6.dp)
                .pointerInput(last) {
                    fun at(x: Float) = seek(Math.round((x / size.width).coerceIn(0f, 1f) * last))
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        at(down.position.x)
                        down.consume()
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { if (it.pressed) { at(it.position.x); it.consume() } }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            val y = size.height - TIMELINE_H.dp.toPx() / 2
            val h = 2.dp.toPx()
            val x = size.width * index.coerceIn(0, last) / last
            drawRect(rest, Offset(0f, y - h / 2), Size(size.width, h))
            drawRect(accent, Offset(0f, y - h / 2), Size(x, h))
            // the rendered frames: runs of cached frames, just under the line
            val n = cached.size
            var j = 0
            while (j < n) {
                if (!cached[j]) { j++; continue }
                val start = j
                while (j < n && cached[j]) j++
                drawRect(Color(0xFFFFD600).copy(alpha = 0.6f), Offset(size.width * start / n, y + h / 2), Size(size.width * (j - start) / n, h))
            }
            // before any of them: the Buffer passes, in purple
            if (buffering >= 0f) drawRect(Color(0xFFAB47BC), Offset(0f, y + h / 2), Size(size.width * buffering, h * 2))
            drawCircle(accent, 5.dp.toPx(), Offset(x, y))
        }
        Box(Modifier.width(48.dp).height(TIMELINE_H.dp), contentAlignment = Alignment.Center) {
            Text("${index + 1}/$frames", fontSize = 10.sp, lineHeight = 11.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** How far the fade behind the buttons at the preview's sides reaches. */
private val EDGE_FADE = 44.dp

/** The timeline's height in the layout, and with the room above it that takes the finger too (dp). */
private const val TIMELINE_H = 14
private const val TIMELINE_TOUCH = 34

/**
 * The ViewButtons on the left of the preview: the transform tools as one bar (Box, Free, Move, Rotate, Scale): tap one to use it on
 * the selected element, tap it again to go back to the box (the default; tapped itself: on / off).
 */
@Composable
private fun TransformViewButtons(ui: EditorUi, vm: EditorViewModel, prefs: AppSettings, modifier: Modifier = Modifier, vertical: Boolean = false) {
    val el = transformed(ui)
    val active = transformTool(ui)
    val tools: @Composable () -> Unit = {
        (listOf(Triple(null, "Box", TRANSFORM_BOX_ICON)) + TRANSFORM_TOOLS).forEach { (k, label, icon) ->
            val on = if (k == null) active == null && prefs.transformBox else k == active
            Box(
                Modifier.size(width = if (vertical) 30.dp else 40.dp, height = if (vertical) 36.dp else 44.dp).buttonFade(on).alpha(edgeButtonAlpha(on))
                    .clickable(enabled = el != null, onClickLabel = if (on) "Stop $label" else label) {
                        if (k == null) toggleTransformBox(ui, vm) else pickTransformTool(ui, vm, if (on) null else k)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon, "$label tool", Modifier.size(if (vertical) 16.dp else 19.dp),
                    tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
    val look = modifier.alpha(if (el == null) 0.4f else 1f)
    if (vertical) Column(look.width(30.dp), horizontalAlignment = Alignment.CenterHorizontally) { tools() }
    else Row(look.padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) { tools() }
}

/**
 * What actually draws the preview: the Settings switch only asks for the GPU; a failure turns it
 * (or the kept layers) off for the session without the switch showing it.
 */
private fun renderModeLine(): String {
    val gpu = com.subspace.stickerlab.anim.GpuFx
    val lc = com.subspace.stickerlab.anim.LayerCache
    return when {
        !gpu.enabled -> "Render CPU (switched off)"
        gpu.failReason != null -> "Render CPU · GPU failed: ${gpu.failReason}"
        lc.failReason != null -> "Render GPU · layer cache failed: ${lc.failReason}"
        !lc.available -> "Render GPU · no layer cache (Android < 14)"
        else -> "Render GPU · layer cache on"
    }
}

/** Memory and frame times over the preview (Settings → "Show performance"). */
@Composable
private fun PerfOverlay(p: PerfStats, modifier: Modifier = Modifier) {
    fun ms(v: Double) = if (v.isNaN()) "–" else "%.1f".format(v)
    val slow = !p.frameMaxMs.isNaN() && p.frameMaxMs > p.targetMs * 1.5
    val lines = listOf(
        "RAM ${p.ramMb} MB · GPU ${p.graphicsMb} · Java ${p.javaMb}",
        "Layers ${p.layersMb}/${p.layersBudgetMb} MB · ${p.layers} · hits ${if (p.layerHitPct < 0) "–" else "${p.layerHitPct}%"}",
        "Frames ${p.framesCached}/${p.frames} · ${p.framesMb} MB",
        "Draw ${ms(p.drawMs)} ms · ahead ${ms(p.aheadMs)} ms",
        "Frametime ${ms(p.frameMs)} / max ${ms(p.frameMaxMs)} ms (${p.targetMs})",
        "Edit → screen ${ms(p.editMs)} ms",
        renderModeLine(),
    )
    Surface(shape = RoundedCornerShape(6.dp), color = Color.Black.copy(alpha = 0.6f), contentColor = Color.White, modifier = modifier) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
            lines.forEachIndexed { i, l ->
                Text(
                    l, fontSize = 10.sp, lineHeight = 12.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    // the time between frames turns orange when frames come late (stutter)
                    color = if ((i == 4 && slow) || (i == 6 && !l.startsWith("Render GPU ·"))) Color(0xFFFFB74D) else Color.White,
                )
            }
        }
    }
}

/** The magnifier in an add menu's title row: opens the search field under it, closes it again ([on]: it is open). */
@Composable
internal fun MenuSearchButton(on: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        Icon(Icons.Filled.Search, if (on) "Close the search" else "Search", tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The add menus' Test switch: on, the tried effect's / motion's settings show under the preview, beside it or in the menu. */
@Composable
private fun TestSplitButton(on: Boolean, onChange: (Boolean) -> Unit) {
    IconButton(onClick = { onChange(!on) }, modifier = Modifier.size(36.dp)) {
        Icon(
            com.subspace.stickerlab.ui.common.AppIcons.SideSettings, if (on) "Test mode on: the settings of the one tried show" else "Test mode: show the settings of the one tried",
            tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The split preview's bar: node [node]'s name (a spinner while [loading]), the layout switch and ✕. */
@Composable
private fun NodeSplitBar(node: com.subspace.stickerlab.data.GNode?, loading: Boolean, stacked: Boolean, onLayout: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(10.dp), color = Color(0xCC202024)) {
        Row(Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (loading) CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.5.dp, color = Color(0xFFB69DF8))
            else Icon(Icons.Filled.VerticalSplit, null, Modifier.size(14.dp), tint = Color(0xFFB69DF8))
            val name = node?.let { n -> n.name.ifBlank { com.subspace.stickerlab.anim.NodeLib.of(n)?.label ?: n.type } } ?: ""
            Text(" $name", fontSize = 11.sp, color = Color.White, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 140.dp))
            SplitLayoutButton(stacked, onLayout, Color.White)
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) { Icon(Icons.Filled.Close, "Close the split preview", Modifier.size(16.dp), tint = Color.White) }
        }
    }
}

/** The least height of the add-effect / add-motion menus (dp), and of the tab row they cover above the bottom panel. */
private const val ADD_MENU_MIN = 260
private const val TAB_ROW_H = 34

/** Dragging up / down sets the bottom panel's height (kept between [min] dp and the most the screen allows); landscape: left / right, its width. */
@Composable
private fun Modifier.panelResize(appPrefs: com.subspace.stickerlab.data.AppPrefs, min: Int = AppSettings.MIN_PANEL_HEIGHT): Modifier {
    if (LocalLandscape.current) return sidePanelResize(appPrefs)
    val max = AppSettings.maxPanelHeight(androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp).coerceAtLeast(min)
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    // where the finger has it, not rounded or cut off: slow moves add up, and past an end it stays with the finger
    val h = remember { floatArrayOf(0f) }
    return gripDrag(androidx.compose.foundation.gestures.Orientation.Vertical, onStart = { h[0] = appPrefs.settings.value.panelHeightDp.coerceIn(min, max).toFloat() }) { dy ->
        h[0] -= dy / density
        val to = h[0].roundToInt().coerceIn(min, max)
        if (to != appPrefs.settings.value.panelHeightDp) appPrefs.update { it.copy(panelHeightDp = to) }
    }
}

/** What the add-effect menu's top bar needs beside its categories: the blend button at its least, search and Test. */
private val FX_BAR_REST = 134.dp

/**
 * The add-effect / add-motion menu's title as a grip (as the node editor's): it covers the bottom
 * panel's own, so dragging it up / down sizes the panel, and the menu over it with it.
 */
@Composable
internal fun AddMenuGrip(title: String, appPrefs: com.subspace.stickerlab.data.AppPrefs, modifier: Modifier) {
    Row(
        modifier.padding(end = 6.dp).height(40.dp).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .panelResize(appPrefs, ADD_MENU_MIN - TAB_ROW_H).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GripDots(MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            title, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp),
        )
    }
}

/** The project cannot be read: a copy of what is left of it ([version] = when that is from; null = only its pictures) or nothing. */
@Composable
private fun BrokenProjectDialog(version: Long?, onCopy: () -> Unit, onClose: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        title = { Text("This project is broken") },
        text = {
            Text(
                "Its file cannot be read. The project is left exactly as it is, so it can still be looked at or fixed.\n\n" +
                    if (version != null) "A copy can be opened from its last good version, " +
                        java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(version)) + "."
                    else "There is no earlier version of it: a copy would be a new scene with its pictures.",
            )
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { busy = true; onCopy() }, enabled = !busy) { Text("Open a copy") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onClose) { Text("Close") } },
    )
}
