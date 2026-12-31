package com.subspace.stickerlab.ui.home

import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ViewDay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import com.subspace.stickerlab.data.AppPrefs
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.ScreenLayout
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.HoldHintSetting
import com.subspace.stickerlab.ui.common.SegmentedBar
import com.subspace.stickerlab.ui.common.Tracks
import com.subspace.stickerlab.ui.common.UiScale
import com.subspace.stickerlab.ui.editor.Foldout
import kotlin.math.roundToInt

/** The tabs of the settings panel. */
val SETTINGS_TABS = listOf("Visual", "Interaction", "Performance", "Caching", "Backup")

/** The settings panel's tab bar (fixed under its title). */
@Composable
fun SettingsTabs(tab: Int, onTab: (Int) -> Unit) {
    val debug = showsDebugTab(androidx.compose.ui.platform.LocalContext.current)
    com.subspace.stickerlab.ui.common.SubNavbar(if (debug) SETTINGS_TABS + "Debug" else SETTINGS_TABS, tab, Modifier.padding(bottom = 6.dp), height = 32.dp, onSelect = onTab)
}

/** The foldouts of each tab, for the button that folds them all. */
private val SETTINGS_FOLDS = listOf(
    listOf("layout", "background", "hierarchy", "holdhints"), listOf("sliders", "touch"),
    listOf("rendering", "ram", "previewres", "nodeeditor", "nodepreviews"), listOf("precalc", "cachedonly"), listOf("backup", "saves", "trash"),
    listOf("projectbench", "debugchoose", "debugrun"),
).map { l -> l.map { "settings/$it" } }

/** The settings' top bar: its title, and the button that folds or unfolds all groups of [tab]. */
@Composable
fun androidx.compose.foundation.layout.RowScope.SettingsHeader(tab: Int) {
    Text("Settings", Modifier.weight(1f), fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
    val folds = com.subspace.stickerlab.ui.common.Folds
    folds.Init()
    val keys = SETTINGS_FOLDS.getOrElse(tab) { emptyList() }
    val open = keys.any { folds.isOpen(it, default = it != "settings/debugchoose") }
    com.subspace.stickerlab.ui.editor.MiniButton(
        if (open) Icons.Filled.KeyboardDoubleArrowUp else Icons.Filled.KeyboardDoubleArrowDown, if (open) "Fold all settings" else "Unfold all settings",
    ) { com.subspace.stickerlab.ui.common.setFolds(keys, !open) }
}

/** The settings of tab [tab] ([SETTINGS_TABS]), each group a foldout. */
@Composable
fun ColumnScope.SettingsContent(
    tab: Int, prefs: AppSettings, appPrefs: AppPrefs,
    /** The project's edge color, shown by the background that is it. */
    matte: Int = prefs.defaultOutput.matteArgb,
    /** Picks the preview background's own color (null: not here). */
    onBackgroundColor: (() -> Unit)? = null,
) {
    fun set(f: (AppSettings) -> AppSettings) = appPrefs.update(f)
    when (tab) {
        0 -> {
            Foldout("settings/layout", "Layout", Icons.Filled.ViewDay) {
                Text("Screen", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
                SegmentedBar(ScreenLayout.entries.map { it.label }, prefs.screenLayout.ordinal, Modifier.fillMaxWidth()) { i ->
                    set { it.copy(screenLayout = ScreenLayout.entries[i]) }
                }
                Note("Landscape: the editor's preview is on the left, its tabs and panels on the right. Auto: turns with the device.")
                // (set when the finger lets go: the screen around them is laid out anew)
                var uiSize by remember(prefs.uiScale) { mutableStateOf(prefs.uiScale) }
                CompactSlider(
                    "UI element size", uiSize, UiScale.MIN_UI..UiScale.MAX_UI, 1f, { uiSize = it }, { set { it.copy(uiScale = uiSize) } }, "%.2f×", track = Tracks.Width,
                )
                var fontSize by remember(prefs.fontScale) { mutableStateOf(prefs.fontScale) }
                CompactSlider(
                    "Font size", fontSize, UiScale.MIN_FONT..UiScale.MAX_FONT, 1f, { fontSize = it }, { set { it.copy(fontScale = fontSize) } }, "%.2f×", track = Tracks.Width,
                )
                Note("How large everything and its texts are, in the whole app but these settings.")
                CompactSlider(
                    "Panel height", prefs.panelHeightDp.toFloat(),
                    AppSettings.MIN_PANEL_HEIGHT.toFloat()..AppSettings.maxPanelHeight(androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp).toFloat(), AppSettings().panelHeightDp.toFloat(),
                    { v -> set { it.copy(panelHeightDp = v.roundToInt()) } }, {}, "%.0f", track = Tracks.Width,
                )
                // (in the dp of the screen, not of these settings)
                val windowWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
                if (com.subspace.stickerlab.ui.editor.isLandscape(prefs.screenLayout) && AppSettings.maxSidePanelWidth(windowWidth) > AppSettings.MIN_SIDE_PANEL_WIDTH) CompactSlider(
                    "Panel width (landscape)", AppSettings.sidePanelWidth(prefs.sidePanelWidthDp, windowWidth).toFloat(),
                    AppSettings.MIN_SIDE_PANEL_WIDTH.toFloat()..AppSettings.maxSidePanelWidth(windowWidth).toFloat(), AppSettings().sidePanelWidthDp.toFloat(),
                    { v -> set { it.copy(sidePanelWidthDp = v.roundToInt()) } }, {}, "%.0f", track = Tracks.Width,
                )
                CompactSlider(
                    "Items per row (add menus)", prefs.pickerColumns.toFloat(),
                    AppSettings.MIN_PICKER_COLUMNS.toFloat()..AppSettings.MAX_PICKER_COLUMNS.toFloat(), AppSettings().pickerColumns.toFloat(),
                    { v -> v.roundToInt().let { n -> if (n != prefs.pickerColumns) set { it.copy(pickerColumns = n) } } }, {}, "%.0f",
                    icon = Icons.Filled.GridView, whole = true,
                )
                CompactToggle(
                    "Effect, motion and particle shape menus: pictures close together with the name written over them (off: larger cards with the name under the picture)", prefs.compactTiles, title = "Compact menus",
                ) { v -> set { it.copy(compactTiles = v) } }
                CompactToggle(
                    "The names on the pictures of the add-effect menu (off: only the one being tried has its name)", prefs.fxNames, title = "Effect names",
                ) { v -> set { it.copy(fxNames = v) } }
                CompactToggle(
                    "The add-effect menu shows on each effect how many variants it has, your saved ones included", prefs.fxVariantCounts, title = "Number of variants",
                ) { v -> set { it.copy(fxVariantCounts = v) } }
                CompactToggle(
                    "Effect and motion menus: favorites in a section of their own at the top, in the effect menu those of the category shown (off: only marked with a star where they are)", prefs.favoritesFirst, title = "Favorites first",
                ) { v -> set { it.copy(favoritesFirst = v) } }
                CompactToggle(
                    "The preview's buttons (lock, eye …) go in a column down the right side and the transform tools down the left, instead of a row along the top",
                    prefs.previewToolsSide, title = "Tools on the sides",
                ) { v -> set { it.copy(previewToolsSide = v) } }
                Text("Test settings of the add menus", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
                SegmentedBar(listOf("Under preview", "Beside it", "In the menu"), if (prefs.testInMenu) 2 else if (prefs.testSide) 1 else 0, Modifier.fillMaxWidth()) { i ->
                    set { it.copy(testInMenu = i == 2, testSide = i == 1, testSplit = true) }
                }
                Note("Where the settings of the effect or motion being tried show. In the menu: right of its list at the bottom of the screen, the preview stays whole.")
                Text("Effect & motion settings", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
                SegmentedBar(listOf("Containers", "Foldouts"), if (prefs.bundleTabs) 0 else 1, Modifier.fillMaxWidth()) { i ->
                    set { it.copy(bundleTabs = i == 0) }
                }
                Note(
                    "Containers: an effect's or motion's settings sit in bundles (Look, Mix · Color, Motion · Place) behind buttons " +
                        "on top of them; the picked one shows. Foldouts: every group is its own box that folds, all below each other.",
                )
            }
            Foldout("settings/background", "Preview background", Icons.Filled.GridView) {
                com.subspace.stickerlab.ui.editor.BackgroundGrid(
                    prefs.background, androidx.compose.ui.graphics.Color(prefs.customBackgroundArgb), androidx.compose.ui.graphics.Color(matte),
                    onSelect = { b -> set { it.copy(background = b) } }, onEditCustom = onBackgroundColor,
                )
                Note("Behind the picture in the editor, only for viewing: the export is transparent or has the background set in the Output tab.")
            }
            Foldout("settings/hierarchy", "Hierarchy", Icons.Filled.ViewDay) {
                CompactToggle(
                    "The mini hierarchy beside the other tabs", prefs.miniHierarchy, title = "Mini hierarchy",
                ) { v -> set { it.copy(miniHierarchy = v) } }
                CompactToggle(
                    "In Layers, the hierarchy's rows scrolled past the top of the panel stay visible above it, faded over the preview (only to look at: taps there reach the preview)",
                    prefs.hierarchyTall, title = "Tall hierarchy",
                ) { v -> set { it.copy(hierarchyTall = v) } }
                CompactToggle(
                    "Anchors listed under the element they are on (also in Library › Anchors)", prefs.anchorsInHierarchy, title = "Anchors in the hierarchy",
                ) { v -> set { it.copy(anchorsInHierarchy = v) } }
                CompactToggle(
                    "The forward / backward arrows on each row (dragging still reorders)", prefs.layerArrows, title = "Arrow buttons",
                ) { v -> set { it.copy(layerArrows = v) } }
                CompactToggle(
                    "The rename button on each row (rename stays in ⋮)", prefs.layerRename, title = "Rename button",
                ) { v -> set { it.copy(layerRename = v) } }
            }
            Foldout("settings/holdhints", "Hold hints", Icons.Filled.PanTool) {
                HoldHintSetting(prefs.holdHint) { v -> set { it.copy(holdHint = v) } }
            }
        }
        1 -> {
            Foldout("settings/sliders", "Sliders", Icons.Filled.TouchApp) {
                CompactToggle(
                    "Double-tap a slider to reset it (no reset buttons)", prefs.doubleTapReset, title = "Double-tap reset",
                ) { v ->
                    set { it.copy(doubleTapReset = v) }
                }
                CompactToggle(
                    "One bar with the name and value inside it, in the effect and motion menus and on the node cards (off: name and value over the track, vertical sliders on nodes with many numbers)", prefs.compactSliders, title = "Compact sliders",
                ) { v -> set { it.copy(compactSliders = v) } }
                CompactToggle(
                    "The settings of effects and motions as small boxes that fill up, with the number and a picture of what it does: slide up or down for quick changes and sideways for fine ones, double tap to reset; tap the name for more, hold it to type (off: bars). Also the Boxes / Bars button over the list of effects", prefs.bubbleSliders, title = "Box sliders",
                ) { v -> set { it.copy(bubbleSliders = v) } }
                CompactToggle(
                    "Put two sliders side by side in all menus to save space (angle sliders, choices and switches keep the full width)", prefs.packSliders, title = "Pack sliders",
                ) { v -> set { it.copy(packSliders = v) } }
                CompactToggle(
                    "Hide the explanation text at the top of an effect's settings", prefs.hideFxDescriptions, title = "Hide effect descriptions",
                ) { v -> set { it.copy(hideFxDescriptions = v) } }
            }
            Foldout("settings/touch", "Touch", Icons.Filled.PanTool) {
                CompactToggle(
                    "An effect's drag handle has to be held a moment before it moves the effect, so scrolling over it doesn't reorder", prefs.holdToDrag, title = "Hold to drag",
                ) { v -> set { it.copy(holdToDrag = v) } }
                CompactToggle(
                    "Move tool: dragging moves the element by the finger's way from where it is (off = absolute: it jumps under the finger)", prefs.relativeTransform, title = "Relative move",
                ) { v -> set { it.copy(relativeTransform = v) } }
            }
        }
        2 -> {
            Foldout("settings/rendering", "Rendering", Icons.Filled.Bolt) {
                Text("Playback frames (editor only)", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
                SegmentedBar(
                    AppSettings.PLAY_DIVISORS.map { d -> if (d == 1) "All" else "÷$d" }, AppSettings.PLAY_DIVISORS.indexOf(prefs.playEvery).coerceAtLeast(0), Modifier.fillMaxWidth(),
                ) { i -> set { it.copy(playEvery = AppSettings.PLAY_DIVISORS[i]) } }
                Note("÷2 and ÷4: the editor plays and draws ahead only every 2nd or 4th frame, at the same speed. Less to draw and less memory while working; exports have every frame.")
                CompactToggle(
                    "Preview and exports drawn on the graphics chip (off = CPU, slower)", prefs.gpuEffects, title = "GPU rendering",
                ) { v ->
                    set { it.copy(gpuEffects = v) }
                }
                CompactToggle(
                    "While you hold an effect in the add menu, only it is drawn on the CPU over the GPU layers below, so it shows at once instead of waiting for the GPU to prepare its shader", prefs.cpuTriedEffects, title = "Tried effects on the CPU",
                ) { v -> set { it.copy(cpuTriedEffects = v) } }
                CompactToggle(
                    "While paused, the editor draws only the frame shown; the rest of the loop is drawn once it plays (the first round can stutter)", prefs.powerSave, title = "Power save",
                ) { v -> set { it.copy(powerSave = v) } }
                CompactToggle(
                    "Skip blurs and other heavy effects in the editor's preview (unless open in the Effects tab; exports draw everything)", prefs.performanceMode, title = "Performance mode",
                ) { v -> set { it.copy(performanceMode = v) } }
                CompactToggle(
                    "Motion blur with fewer copies, and per-pixel values in Effects nodes with fewer steps, in the editor's preview: faster, a bit coarser (exports draw everything)", prefs.draftPreview, title = "Draft preview",
                ) { v -> set { it.copy(draftPreview = v) } }
                CompactToggle(
                    "Finished frames stay on the graphics chip (video exports too, straight into the encoder), and what does not change is drawn once. Looks exactly the same; Debug > Speedups compares", prefs.fastGpu, title = "Fast GPU paths",
                ) { v -> set { it.copy(fastGpu = v) } }
                CompactToggle(
                    "Glare, Bones, material looks, large Node effects and some 20 others (Neon edges, Gooey, Inflate…) take shorter ways that can differ faintly (mostly on edges and glows), in the editor and in exports", prefs.fastApproximate, title = "Fast approximate effects",
                ) { v -> set { it.copy(fastApproximate = v) } }
                CompactToggle(
                    "Images under warps drawn in the preview as exports draw them: sharper, no cut edges (slower; exports always do)", prefs.exactPreview, title = "Exact distortions",
                ) { v -> set { it.copy(exactPreview = v) } }
                CompactToggle(
                    "While you edit an element, the elements below and above it are kept merged into one picture each, so a change redraws only it (Normal blend only; uses some GPU memory)", prefs.combineAround, title = "Layer Pre Merging",
                ) { v -> set { it.copy(combineAround = v) } }
                CompactToggle(
                    "Memory use and frame times over the editor's preview", prefs.showPerf, title = "Performance overlay",
                ) { v ->
                    set { it.copy(showPerf = v) }
                }
                CompactToggle(
                    "Experimental: set the number of render workers yourself", prefs.workerCount > 0, title = "Custom render workers",
                ) { v ->
                    set { it.copy(workerCount = if (v) 3 else 0) }
                }
                if (prefs.workerCount > 0) {
                    CompactSlider(
                        "Render workers", prefs.workerCount.coerceAtMost(AppSettings.MAX_WORKERS).toFloat(), 1f..AppSettings.MAX_WORKERS.toFloat(), 3f,
                        { v -> v.roundToInt().let { n -> if (n != prefs.workerCount) set { it.copy(workerCount = n) } } }, {}, "%.0f", whole = true,
                    )
                    // any count, past the slider's end too (no cap)
                    var typed by androidx.compose.runtime.remember(prefs.workerCount) { androidx.compose.runtime.mutableStateOf(prefs.workerCount.toString()) }
                    androidx.compose.material3.OutlinedTextField(
                        typed,
                        { t ->
                            typed = t.filter { it.isDigit() }.take(6)
                            typed.toIntOrNull()?.takeIf { it >= 1 && it != prefs.workerCount }?.let { n -> set { it.copy(workerCount = n) } }
                        },
                        label = { Text("Custom count") },
                        supportingText = { Text("Any number from 1, no upper limit (the slider goes to ${AppSettings.MAX_WORKERS})") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                        keyboardActions = com.subspace.stickerlab.ui.common.submitActions(),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    )
                    Note(
                        "Frames drawn at once in the editor's preview and in exports. Off = chosen automatically from the cores and " +
                            "the free memory. A fixed count skips that check: too many at a big export size can make saving fail " +
                            "(out of memory). The phone may also get warm.",
                    )
                }
            }
            Foldout("settings/ram", "Memory (RAM)", Icons.Filled.Memory) {
                CompactSlider(
                    "Cache memory (MB)", prefs.cacheMemoryMb.toFloat(),
                    AppSettings.MIN_CACHE_MB.toFloat()..AppSettings.MAX_CACHE_MB.toFloat(), AppSettings.DEFAULT_CACHE_MB.toFloat(),
                    { v ->
                        val mb = ((v / AppSettings.CACHE_STEP_MB).roundToInt() * AppSettings.CACHE_STEP_MB).coerceIn(AppSettings.MIN_CACHE_MB, AppSettings.MAX_CACHE_MB)
                        if (mb != prefs.cacheMemoryMb) set { it.copy(cacheMemoryMb = mb) }
                    },
                    {}, "%.0f", track = Tracks.Width,
                )
                Note(
                    "How much the editor may keep of drawn layers and frames, so edits and playback do not draw everything " +
                        "again. More = smoother on big projects. The free memory of the device is respected.",
                )
                CompactToggle(
                    "Keep only layers that are slow to draw", prefs.ramSaver, title = "RAM saver",
                ) { v ->
                    set { it.copy(ramSaver = v) }
                }
                Note(
                    "Every kept layer remembers how long it took to draw on this phone. Quick ones (under 2 ms) are drawn again " +
                        "each frame instead of kept, and when memory runs short the layers that save the least time go first. " +
                        "Less memory, a bit more drawing.",
                )
                CompactToggle(
                    "Every second frame first", prefs.steppedRendering, title = "Stepped rendering",
                ) { v ->
                    set { it.copy(steppedRendering = v) }
                }
                Note("After a change, playback runs choppy at once and fills in the frames between while it plays.")
            }
            Foldout("settings/previewres", "Menu preview resolution", Icons.Filled.Image) {
                PreviewPxSlider("Effect previews (px)", prefs.livePreview) { n -> set { it.copy(livePreviewPx = n) } }
                Note("The live previews in the add-effect and add-motion menus, drawn on your image. Lower = drawn faster, less memory.")
                Text("Preview frames", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
                SegmentedBar(
                    AppSettings.PREVIEW_FRAME_DIVISORS.map { d -> if (d == 1) "All" else "÷$d" },
                    AppSettings.PREVIEW_FRAME_DIVISORS.indexOf(prefs.previewDivisor), Modifier.fillMaxWidth(),
                ) { i -> set { it.copy(previewFrameDivisor = AppSettings.PREVIEW_FRAME_DIVISORS[i]) } }
                Note("The live previews draw only every n-th frame (of 12). Higher = drawn faster, less memory, choppier.")
                PreviewPxSlider("Cached previews (px)", prefs.cachedPreview) { n -> set { it.copy(cachedPreviewPx = n) } }
                Note("The previews kept on disk (on a sample picture and a sample text). Changing it draws them again when needed.")
            }
            Foldout("settings/nodeeditor", "Node editor", Icons.Filled.AccountTree) {
                CompactToggle(
                    "The selected node's inputs and outputs as a row of big sockets at the bottom of the node canvas: drag wires out of them or drop wires on them", prefs.nodeDock, title = "Big sockets of the selected node",
                ) { v -> set { it.copy(nodeDock = v) } }
                CompactToggle(
                    "A wire held over a node for a moment shows that node's sockets as a row of big ones at the top, to drop it on", prefs.nodeHoldFields, title = "Big sockets of a node held over",
                ) { v -> set { it.copy(nodeHoldFields = v) } }
                CompactToggle(
                    "While a wire is held, the name of the field it would connect to at the top left of the node editor", prefs.nodeWireName, title = "Name the field a wire goes to",
                ) { v -> set { it.copy(nodeWireName = v) } }
                CompactToggle(
                    "One finger never moves the view (the node canvas and the unlocked preview), only two do", prefs.twoFingerPan, title = "Pan with two fingers only",
                ) { v -> set { it.copy(twoFingerPan = v) } }
                CompactToggle(
                    "A corner at the bottom right of the node canvas where one finger always moves the view, also with panning set to two fingers", prefs.nodePanZone, title = "One-finger pan corner",
                ) { v -> set { it.copy(nodePanZone = v) } }
                CompactToggle(
                    "A node put into a wire moves the nodes before it left when there is no room for it", prefs.nodeInsertMoves, title = "Insert moves the nodes before",
                ) { v -> set { it.copy(nodeInsertMoves = v) } }
                CompactToggle(
                    "Deleting a node with a wire in and a wire out leaves a joint in its place, so what came in stays connected to what it went to", prefs.nodeDeleteJoint, title = "Delete leaves a joint",
                ) { v -> set { it.copy(nodeDeleteJoint = v) } }
                CompactToggle(
                    "Deleting a node between others moves the nodes before it right, closing the gap", prefs.nodeDeleteMoves, title = "Delete moves the nodes before",
                ) { v -> set { it.copy(nodeDeleteMoves = v) } }
            }
            Foldout("settings/nodepreviews", "Node previews", Icons.Filled.Image) {
                CompactToggle(
                    "Selecting a node shows the lowest and highest value of each of its outputs beside it, over the element and the whole loop", prefs.nodeOutRanges, title = "Output ranges",
                ) { v -> set { it.copy(nodeOutRanges = v) } }
                CompactToggle(
                    "A small picture of each node's result over its card in the node editor", prefs.nodePreviews, title = "Node previews",
                ) { v -> set { it.copy(nodePreviews = v) } }
                if (prefs.nodePreviews) {
                    PxSlider("Node previews (px)", prefs.nodePx, AppSettings.MIN_NODE_PX, AppSettings.MAX_NODE_PX, AppSettings.DEFAULT_NODE_PX, 16) { n ->
                        set { it.copy(nodePreviewPx = n) }
                    }
                    Note("Every node shows the frame the editor is paused at. Lower = drawn faster after a change, less memory.")
                    PxSlider("Selected node (px)", prefs.nodeSelPx, AppSettings.MIN_NODE_SELECTED_PX, AppSettings.MAX_NODE_SELECTED_PX, AppSettings.DEFAULT_NODE_SELECTED_PX, 32) { n ->
                        set { it.copy(nodeSelectedPx = n) }
                    }
                    CompactToggle(
                        "The selected node's picture plays the loop (off = a still at the paused frame, like the others)", prefs.nodeAnimateSelected, title = "Animate the selected node",
                    ) { v -> set { it.copy(nodeAnimateSelected = v) } }
                }
                CompactToggle(
                    "The blend menu shows the effect in every blend mode, as a small picture (also switched in the menu itself)", prefs.blendPreviews, title = "Blend mode previews",
                ) { v -> set { it.copy(blendPreviews = v) } }
                PxSlider("Blend mode previews (px)", prefs.blendPx, AppSettings.MIN_BLEND_PX, AppSettings.MAX_BLEND_PX, AppSettings.DEFAULT_BLEND_PX, 8) { n ->
                    set { it.copy(blendPreviewPx = n) }
                }
                Note("Each mode is drawn once at the paused frame. Lower = drawn faster, less memory.")
            }
        }
        SETTINGS_TABS.size -> DebugSettings()
        4 -> {
            Foldout("settings/backup", "Presets & backup", Icons.Filled.Backup) {
                PresetTransferSetting()
            }
            Foldout("settings/saves", "Project saves", Icons.Filled.History) {
                CompactSlider(
                    "Saves per project", prefs.projectVersions.toFloat(), LabStore.MIN_VERSIONS.toFloat()..LabStore.MAX_VERSIONS.toFloat(), LabStore.DEFAULT_VERSIONS.toFloat(),
                    { v -> v.roundToInt().let { n -> if (n != prefs.projectVersions) set { it.copy(projectVersions = n) } } }, {}, "%.0f", whole = true,
                )
                Note("Earlier states of a project to go back to, made while you edit and spread from minutes back to days back, and as many of your own on top. Find them by holding a project > Saves, or at the top of the editor's settings.")
            }
            Foldout("settings/trash", "Trash", Icons.Filled.Delete) { TrashSetting() }
        }
        else -> {
            Foldout("settings/precalc", "Preview cache", Icons.Filled.Cached) {
                PreviewCacheSetting()
            }
            Foldout("settings/cachedonly", "Cached previews only", Icons.Filled.Speed) {
                CompactToggle(
                    "Effect menu: previews drawn on your image (off: on a sample picture, faster)", prefs.effectPreviewsOnImage, title = "Effect previews on my image",
                ) { v ->
                    set { it.copy(effectPreviewsOnImage = v) }
                }
                CompactToggle(
                    "Motion menu: previews on the app logo only (nothing drawn on your image, faster)", prefs.cachedMotionPreviews, title = "Cached motion previews",
                ) { v ->
                    set { it.copy(cachedMotionPreviews = v) }
                }
            }
        }
    }
    Note("GIFs are saved to Pictures/StickerLab. Output settings for new projects: Output tab → \"Use for new projects\".")
}

/** A preview resolution in steps of [AppSettings.PREVIEW_STEP_PX]. */
@Composable
private fun PreviewPxSlider(label: String, value: Int, onChange: (Int) -> Unit) {
    CompactSlider(
        label, value.toFloat(),
        AppSettings.MIN_PREVIEW_PX.toFloat()..AppSettings.MAX_PREVIEW_PX.toFloat(), AppSettings.DEFAULT_PREVIEW_PX.toFloat(),
        { v ->
            val n = ((v / AppSettings.PREVIEW_STEP_PX).roundToInt() * AppSettings.PREVIEW_STEP_PX)
                .coerceIn(AppSettings.MIN_PREVIEW_PX, AppSettings.MAX_PREVIEW_PX)
            if (n != value) onChange(n)
        },
        {}, "%.0f", track = Tracks.Width,
    )
}

/** A resolution from [min] to [max] px in steps of [step]. */
@Composable
private fun PxSlider(label: String, value: Int, min: Int, max: Int, def: Int, step: Int, onChange: (Int) -> Unit) {
    CompactSlider(
        label, value.toFloat(), min.toFloat()..max.toFloat(), def.toFloat(),
        { v -> val n = ((v / step).roundToInt() * step).coerceIn(min, max); if (n != value) onChange(n) },
        {}, "%.0f", track = Tracks.Width,
    )
}

@Composable
internal fun Note(text: String) {
    Text(
        text, fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(4.dp),
    )
}
