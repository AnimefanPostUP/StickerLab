package com.subspace.stickerlab.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** Preview background behind the transparent parts of the animation (not part of the GIF). */
@Serializable
enum class PreviewBackground(val label: String) {
    CHECKER_LIGHT("Light checker"),
    CHECKER_DARK("Dark checker"),
    CHAT_LIGHT("Chat light"),
    CHAT_DARK("Chat dark"),
    WHITE("White"),
    BLACK("Black"),
    GREEN("Green"),
    MATTE("GIF matte"),
    CUSTOM("Custom"),
}

/** The helper drawings over the editor preview that the eye button's menu hides one by one. */
enum class OverlayPart(val label: String) {
    BONES("Bones"),
    ANCHORS("Anchors"),
    POINTS("Effect anchors & path points"),
    SELECTION("Selection frame"),
    EMPTIES("Empties"),
    PARENT("Parent line"),
    PATH("Motion path"),
}

/** How the screen is laid out: turning with the device, or fixed ([LANDSCAPE]: the editor's preview on the left, its panels on the right). */
enum class ScreenLayout(val label: String) { AUTO("Auto"), PORTRAIT("Portrait"), LANDSCAPE("Landscape") }

/** The mark on buttons and tiles that do something when held, so the hold actions can be found. */
enum class HoldHint(val label: String) { OFF("Off"), HAT("Hat"), DOT("Dot"), SQUARE("Square"), TRIANGLE("Triangle") }

/** What an effect's bar can show besides its name and menu ([on]: shown unless switched off, [AppSettings.fxBar]). */
enum class FxBarItem(val label: String, val on: Boolean = true) {
    COLOR("Colors", false),
    BLEND("Blend mode"),
    OPACITY("Opacity"),
    SWITCH("On / off"),
    ADD("Add under"),
    COPY("Copy"),
    PASTE("Paste"),
    LINK("Link"),
    ARROWS("Arrows"),
    CAMERA_STATIC("Camera static", false),
    NODES("Edit nodes"),
    FRAMES("Animated preview"),
}

/** What a motion's bar can show besides its name and menu ([on]: shown unless switched off, [AppSettings.motionBar]). */
enum class MotionBarItem(val label: String, val on: Boolean = true) {
    AMOUNT("Amount", false),
    BLEND("Additive / Overwrite"),
    ARROWS("Arrows"),
    SWITCH("On / off"),
    DELETE("Remove"),
    FRAMES("Animated preview"),
}

/** App-wide settings (not per project). */
@Serializable
data class AppSettings(
    val doubleTapReset: Boolean = false,
    /**
     * The mark on things that can be held ([HoldHint]). Stored as "holdMark": the first version
     * ("holdHint") saved Triangle as its default, the hat replaces it once.
     */
    @kotlinx.serialization.SerialName("holdMark")
    val holdHint: HoldHint = HoldHint.HAT,
    val panelHeightDp: Int = 236,
    /** How large everything in the app is, and its texts besides, on top of the device's own sizes (not the settings themselves). */
    val uiScale: Float = 1f,
    val fontScale: Float = 1f,
    /** Portrait or landscape ([ScreenLayout]). */
    val screenLayout: ScreenLayout = ScreenLayout.AUTO,
    /** Landscape layout: the width of the panels on the right (see [sidePanelWidth]). */
    val sidePanelWidthDp: Int = 400,
    /** The settings panel's height as dragged, upright and in the landscape layout (0 = not dragged yet: its usual height). */
    val settingsHeightDp: Int = 0,
    val settingsSideHeightDp: Int = 0,
    /** The add menus' test settings: their share of the preview's room, under it and beside it. */
    val testShareUnder: Float = 0.5f,
    val testShareSide: Float = 0.5f,
    /** The same in the menu itself ([testInMenu]): their share of its width. */
    val testShareMenu: Float = 0.5f,
    /** The add menus' test settings: shown, and beside the preview instead of under it. */
    val testSplit: Boolean = false,
    val testSide: Boolean = false,
    /** They are in the add menu, right of its list, and leave the preview whole ([testSide] is for when this is off). */
    val testInMenu: Boolean = false,
    /** The node editor's split preview: shown, and the node under the scene instead of beside it. */
    val nodeSplit: Boolean = false,
    val nodeStacked: Boolean = false,
    /** The node editor's height as dragged (its share of the screen). */
    val nodeHeight: Float = 0.58f,
    val background: PreviewBackground = PreviewBackground.CHECKER_LIGHT,
    val customBackgroundArgb: Int = 0xFF7E57C2.toInt(),
    val colorPickerView: Int = 0,
    val colorPickerChannels: Int = 0,
    /** Output settings new projects start with. */
    val defaultOutput: OutputSettings = OutputSettings(),
    val columns: Int = 3,
    val newOpen: Boolean = true,
    /** Frames drawn on the GPU (preview and exports; off = always the CPU). */
    val gpuEffects: Boolean = true,
    /** An effect tried from the add menu is drawn on the CPU over the GPU layers ([com.subspace.stickerlab.anim.CpuTry]). */
    val cpuTriedEffects: Boolean = true,
    /**
     * The most memory the editor's preview caches may use (MB): finished element layers on the GPU
     * and rendered frames. The device's free memory can still allow less.
     */
    val cacheMemoryMb: Int = DEFAULT_CACHE_MB,
    /** The editor shows memory use and frame times over the preview. */
    val showPerf: Boolean = false,
    /** The mini hierarchy beside the bottom panel (pick elements from any tab). */
    val miniHierarchy: Boolean = true,
    /** The preview's buttons (lock, eye …) and transform tools sit in columns on the screen's sides instead of a row along the top. */
    val previewToolsSide: Boolean = true,
    /** The preview's transform tools (top left) and its buttons (top right) are shown; each corner has a button for it. */
    val previewToolsShown: Boolean = true,
    /** The selected element's box with its turn and scale handles on the paused preview, while no transform tool is on. */
    val transformBox: Boolean = true,
    /** The menus' previews drawn by an older version of the app are kept (else a new version draws them all again). */
    val keepPreviews: Boolean = true,
    val previewButtonsShown: Boolean = true,
    /** The mini hierarchy reaches up past the bottom menu to the top, see-through and faded (over the preview). */
    val hierarchyTall: Boolean = false,
    /** Anchors listed in the hierarchy under the element they are on (Anchors menu). */
    val anchorsInHierarchy: Boolean = true,
    /** Hierarchy rows: the forward / backward arrow buttons. Hidden at first (stored as "layerArrowsV2": the first version defaulted to shown, this resets it once). */
    @kotlinx.serialization.SerialName("layerArrowsV2")
    val layerArrows: Boolean = false,
    /** Effect and motion bars: the up / down arrow buttons, as set before each had its own choice ([fxBar], [motionBar]). */
    val fxArrows: Boolean = true,
    /** Hierarchy rows: the rename button (rename stays in ⋮). */
    val layerRename: Boolean = true,
    /** Texture Editor: its tools on the right side (else the left). */
    val boneToolsRight: Boolean = true,
    /** Bone Editor: split view (the element animated on top, the bone system below). */
    val boneSplit: Boolean = false,
    /** How much of the split view the animated half takes (0.2..0.8). */
    val boneSplitAt: Float = 0.5f,
    /** Layers › Depth: the layers as planes seen from the side, in the split upper screen; [depthPlanesSide]: beside the preview, not under it. */
    val depthPlanes: Boolean = true,
    val depthPlanesSide: Boolean = false,
    /** Bone Editor: the rest of the scene shown around the element. */
    val boneShowScene: Boolean = false,
    /** Bone Editor: the element's children hidden. */
    val boneHideChildren: Boolean = false,
    /** Bone Editor: the bones drawn over the picture. */
    val boneShowBones: Boolean = true,
    /** Bone Editor: playback speed and frame count of the test animation (multipliers). */
    val boneSpeed: Float = 1f,
    val boneFrames: Float = 1f,
    /** Bone Editor: the test animation ("own" = the element's own motion, else a motion name). */
    val boneTestMotion: String = "own",
    /** Bones tab: the names of all bones shown on the preview (not only the selected one's). */
    val boneAllNames: Boolean = false,
    /** Bone Editor: a dragged joint moves by this share of the finger's way (fine placing). */
    val boneJointSpeed: Float = 0.25f,
    /** Pictures per row in the add-effect / add-motion menus and the prefabs ([MIN_PICKER_COLUMNS]..[MAX_PICKER_COLUMNS]). */
    val pickerColumns: Int = 4,
    /** Particles per row in the list of a system's different particles. */
    val particleColumns: Int = 8,
    /** Editor preview: what the noise does to the selected system's particles is drawn over them. */
    val noiseOverlay: Boolean = false,
    /** Edge (px) of the live previews in the add-effect / add-motion menus (drawn on the selected image). */
    val livePreviewPx: Int = DEFAULT_PREVIEW_PX,
    /** Edge (px) of the cached menu previews (on the app logo / sample text; backgrounds a bit smaller). */
    val cachedPreviewPx: Int = DEFAULT_PREVIEW_PX,
    /** The live menu previews draw only every n-th of their frames (one of [PREVIEW_FRAME_DIVISORS]): faster, choppier. */
    val previewFrameDivisor: Int = 1,
    /** Editor preview: the helper drawings (bones, anchors, selection…) all switched off by the eye button. */
    val overlayOff: Boolean = false,
    /** Editor preview: the helper drawings hidden one by one (see [OverlayPart], by name). */
    val overlayHidden: Set<String> = emptySet(),
    /**
     * Performance mode: heavy effects (blurs and the like) are skipped in the editor preview, except
     * the effect open in the Effects tab. Exports always draw everything.
     */
    val performanceMode: Boolean = false,
    /** The editor's preview draws effects made of many copies with fewer of them ([DraftPreview]). Exports never do. */
    val draftPreview: Boolean = false,
    /** The shorter ways through the graphics chip ([com.subspace.stickerlab.anim.GpuFast]); same pictures. */
    // (saved under a new name when it became on by default: every setting is saved, so the old
    // "off" of an install would have stayed)
    @SerialName("gpuPaths") val fastGpu: Boolean = true,
    /** Faster, slightly different effects, in the editor and in exports ([com.subspace.stickerlab.anim.GpuFast.approximate]). */
    @SerialName("gpuApproximate") val fastApproximate: Boolean = true,
    /** The editor plays (and draws ahead) only every n-th frame, one of [PLAY_DIVISORS]. Exports have them all. */
    val playEvery: Int = 1,
    /** The preview's view can be zoomed and moved (the lock button; where it is, is kept per project). */
    val viewUnlocked: Boolean = false,
    /** Timeline: how many frames its jump buttons go; 0 = from marker to marker. */
    val timelineJump: Int = 5,
    /** Preview: how strongly the bones are drawn, and those that are not picked while one is. */
    val boneOpacity: Float = 1f,
    val boneOthersOpacity: Float = 1f,
    /** The Bone Editor has its own instead of [boneOpacity]. */
    val boneEditorOpacity: Float = 1f,
    /** Power save: the editor renders the loop's frames ahead only while it plays; paused, only the frame shown. */
    val powerSave: Boolean = false,
    /** Earlier versions each project keeps ([LabStore.keepVersions]). */
    val projectVersions: Int = LabStore.DEFAULT_VERSIONS,
    /** Add-effect menu: every effect shows its cached preview (on the logo), none is drawn on the image. */
    @kotlinx.serialization.SerialName("effectPreviewsOnSticker") val effectPreviewsOnImage: Boolean = false,
    /** Add-motion menu: every motion shows its cached preview (on the logo), none is drawn on the image. */
    val cachedMotionPreviews: Boolean = false,
    /**
     * Experimental: how many frames the editor's ahead workers and the exports draw at once
     * (1 or more, no cap: the slider goes to [MAX_WORKERS], the number field past it); 0 = automatic (from the cores and the free memory). A fixed count skips
     * the up-front memory check: exports still thin out on their own when the Java heap fills
     * (ParallelFrames' HeapGate), the editor's ahead workers do not.
     */
    val workerCount: Int = 0,
    /**
     * RAM saver: layers that were quick to draw (under 2 ms) are not kept, and when room is needed
     * the cheapest per byte go first ([com.subspace.stickerlab.anim.LayerCache.ramSaver]).
     */
    val ramSaver: Boolean = false,
    /**
     * The editor's preview draws distortions exactly, as exports do ([com.subspace.stickerlab.anim.ShaderChain]):
     * backgrounds without edges under warps and the camera, but redrawn every frame instead of kept.
     */
    val exactPreview: Boolean = false,
    /** The editor combines the elements below and above the one being edited ([com.subspace.stickerlab.anim.LayerHistory.combineAround]). */
    val combineAround: Boolean = true,
    /** Stepped rendering: after a change every second frame is drawn first, so playback runs (choppy) sooner. */
    val steppedRendering: Boolean = true,
    /** Effects list: the drag handle has to be held a moment before it drags (a quick swipe over it scrolls). */
    val holdToDrag: Boolean = true,
    /** Move tool: a drag moves the element by the finger's way (relative), instead of putting it under the finger. */
    val relativeTransform: Boolean = true,
    /** Effects tab: number sliders sit two per row (saves space, shows more at once). */
    val packSliders: Boolean = true,
    /** Sliders are one bar with the name and value inside, in the menus and on the node cards (off: those over the track). */
    val compactSliders: Boolean = true,
    /** The settings in effect and motion cards are bubbles in groups instead of bars (being tried out). */
    val bubbleSliders: Boolean = true,
    /** Add menus: tiles close together, each only its picture with the name written over it (off: the name under it, in a rounded card). */
    val compactTiles: Boolean = true,
    /** The add-effect menu's tiles have the effect's name. */
    val fxNames: Boolean = true,
    /** The add-effect menu's tiles have the number of the effect's variants. */
    val fxVariantCounts: Boolean = false,
    /** The add-effect menu lists all variants among the effects, each in its category. */
    val fxAllVariants: Boolean = false,
    /**
     * Effect and motion cards: their settings bundled behind one row of category buttons, the
     * picked bundle in a container (false = every group a foldout box, all below each other).
     */
    val bundleTabs: Boolean = true,
    /** Effect cards: the effect's description at the top of its settings is hidden. */
    val hideFxDescriptions: Boolean = true,
    /** Node editor: a small picture of each node's result over its card ([com.subspace.stickerlab.anim.NodeThumbs]). */
    val nodePreviews: Boolean = true,
    /** Node editor: the lowest and highest value of each output beside its socket, on the selected node ([com.subspace.stickerlab.anim.NodeRanges.outputs]). */
    val nodeOutRanges: Boolean = true,
    /** Node editor: edge (px) of the nodes' pictures (a still of the editor's paused frame). */
    val nodePreviewPx: Int = DEFAULT_NODE_PX,
    /** The blend menu shows a small picture of the effect in every mode (its switch in the menu). */
    val blendPreviews: Boolean = false,
    /** Those pictures' size (px, square). */
    val blendPreviewPx: Int = DEFAULT_BLEND_PX,
    /** Node editor: edge (px) of the selected node's bigger picture. */
    val nodeSelectedPx: Int = DEFAULT_NODE_SELECTED_PX,
    /** Node editor: the selected node's picture plays the loop (off = a still, like the others). */
    val nodeAnimateSelected: Boolean = true,
    /** Node editor: moved nodes snap to the dot grid (by their sockets), wire lanes to a ten times finer one. */
    val nodeGrid: Boolean = false,
    /** Node canvas and unlocked preview: one finger never moves the view, only two do. */
    val twoFingerPan: Boolean = false,
    /** Node canvas: a corner at the bottom right where one finger moves the view, also with [twoFingerPan]. */
    val nodePanZone: Boolean = false,
    /** Node editor: the selected node's inputs and outputs as big fields at the canvas's bottom, to drag wires from and to. */
    val nodeDock: Boolean = false,
    /** Node editor: a wire held over a node shows that node's sockets as big fields at the canvas's top. */
    val nodeHoldFields: Boolean = true,
    /** Node editor: while a wire is held, the name of the field it would go to at the canvas's top left. */
    val nodeWireName: Boolean = true,
    /** Node editor: a node put into a wire moves the nodes before it left when there is no room for it. */
    val nodeInsertMoves: Boolean = true,
    /** Node editor: deleting a node between others moves the nodes before it right, closing the gap. */
    val nodeDeleteMoves: Boolean = false,
    /** Node editor: a deleted node with a wire in and out leaves a joint, so its wires stay connected. */
    val nodeDeleteJoint: Boolean = true,
    /** The favorite effects, backgrounds and motions ([Favorites] keys): marked with a star in the add menus. */
    val favorites: Set<String> = emptySet(),
    /** Add menus: the favorites are listed first, in a section of their own (off: only marked). */
    val favoritesFirst: Boolean = false,
    /** The frame debugger: infos and buttons its lists leave out, by name. */
    val debugHidden: Set<String> = emptySet(),
    /** Several elements selected: how their effects are matched ([SharedEffects]). */
    val sharedFromBottom: Boolean = false,
    val sharedSameCount: Boolean = false,
    val sharedSingle: Boolean = false,
    /** Several elements selected: turned and scaled each about itself, not about the middle of all. */
    val pickedEachOwn: Boolean = false,
    /** What the effects' bars show, where it differs from the default ([FxBarItem] by name). */
    val fxBar: Map<String, Boolean> = emptyMap(),
    /** The same for the motions' bars ([MotionBarItem] by name). */
    val motionBar: Map<String, Boolean> = emptyMap(),
    /** The animated preview in an effect's header: how many frames of the loop it plays. */
    val fxFrames: Int = DEFAULT_FX_FRAMES,
    /** It draws only that effect on the element (off: all of the element's effects). */
    val fxFramesAlone: Boolean = true,
) {
    fun shows(i: FxBarItem): Boolean = fxBar[i.name] ?: if (i == FxBarItem.ARROWS) fxArrows else i.on
    fun shows(i: MotionBarItem): Boolean = motionBar[i.name] ?: if (i == MotionBarItem.ARROWS) fxArrows else i.on
    fun toggled(i: FxBarItem): AppSettings = copy(fxBar = fxBar + (i.name to !shows(i)))
    fun toggled(i: MotionBarItem): AppSettings = copy(motionBar = motionBar + (i.name to !shows(i)))

    /** These settings with [key] ([Favorites]) added to the favorites, or taken out when it is one. */
    fun toggleFavorite(key: String): AppSettings = copy(favorites = if (key in favorites) favorites - key else favorites + key)

    /** [cacheMemoryMb] in bytes. */
    val cacheBytes: Long get() = cacheMemoryMb.coerceIn(MIN_CACHE_MB, MAX_CACHE_MB).toLong() shl 20
    val livePreview: Int get() = livePreviewPx.coerceIn(MIN_PREVIEW_PX, MAX_PREVIEW_PX)
    val cachedPreview: Int get() = cachedPreviewPx.coerceIn(MIN_PREVIEW_PX, MAX_PREVIEW_PX)
    val previewDivisor: Int get() = previewFrameDivisor.takeIf { it in PREVIEW_FRAME_DIVISORS } ?: 1
    val nodePx: Int get() = nodePreviewPx.coerceIn(MIN_NODE_PX, MAX_NODE_PX)
    val blendPx: Int get() = blendPreviewPx.coerceIn(MIN_BLEND_PX, MAX_BLEND_PX)
    val fxFrameCount: Int get() = fxFrames.coerceIn(1, MAX_FX_FRAMES)
    val nodeSelPx: Int get() = nodeSelectedPx.coerceIn(MIN_NODE_SELECTED_PX, MAX_NODE_SELECTED_PX)

    companion object {
        const val DEFAULT_FX_FRAMES = 9
        const val MAX_FX_FRAMES = 36
        const val MIN_PICKER_COLUMNS = 3
        const val MAX_PICKER_COLUMNS = 16
        const val MIN_PREVIEW_PX = 64
        const val MAX_PREVIEW_PX = 256
        const val DEFAULT_PREVIEW_PX = 128
        /** The preview resolution sliders move in steps of this many px. */
        const val PREVIEW_STEP_PX = 16
        const val MIN_NODE_PX = 32
        const val MAX_NODE_PX = 128
        const val DEFAULT_NODE_PX = 64
        const val MIN_BLEND_PX = 32
        const val MAX_BLEND_PX = 192
        const val DEFAULT_BLEND_PX = 72
        const val MIN_NODE_SELECTED_PX = 64
        const val MAX_NODE_SELECTED_PX = 384
        const val DEFAULT_NODE_SELECTED_PX = 192
        /** Divisors of the menu previews' 12 frames (12, 6, 4, 3, 2 frames drawn). */
        /** Playback in the editor: every frame, every 2nd or every 4th ([playEvery]). */
        val PLAY_DIVISORS = listOf(1, 2, 4)
        val PREVIEW_FRAME_DIVISORS = listOf(1, 2, 3, 4, 6)
        const val MIN_PANEL_HEIGHT = 160
        /** The bottom panel goes up to this part of the screen's height. */
        const val MAX_PANEL_FRACTION = 0.8f
        /** [testShareUnder] / [testShareSide] / [testShareMenu] stay between these: neither the picture nor the settings vanish. */
        const val MIN_TEST_SHARE = 0.2f
        const val MAX_TEST_SHARE = 0.8f
        /** The bottom panel's greatest height (dp) on a screen [screenHeightDp] high: [MAX_PANEL_FRACTION] of it. */
        fun maxPanelHeight(screenHeightDp: Int): Int = maxOf(MIN_PANEL_HEIGHT, (screenHeightDp * MAX_PANEL_FRACTION).toInt())
        /** The settings panel's dragged height on a screen [screenHeightDp] high; null = not dragged yet. */
        fun settingsHeight(heightDp: Int, screenHeightDp: Int): Int? =
            if (heightDp <= 0) null else heightDp.coerceAtLeast(MIN_PANEL_HEIGHT).coerceAtMost(screenHeightDp)
        const val MIN_SIDE_PANEL_WIDTH = 300
        /** The side panel goes up to this part of the screen's width. */
        const val MAX_SIDE_PANEL_FRACTION = 0.7f
        /** The side panel's greatest width (dp) on a screen [screenWidthDp] wide. */
        fun maxSidePanelWidth(screenWidthDp: Int): Int = (screenWidthDp * MAX_SIDE_PANEL_FRACTION).toInt()
        /** The side panel's width for the wanted [widthDp] on a screen [screenWidthDp] wide (the preview always keeps some room). */
        fun sidePanelWidth(widthDp: Int, screenWidthDp: Int): Int = widthDp.coerceAtLeast(MIN_SIDE_PANEL_WIDTH).coerceAtMost(maxSidePanelWidth(screenWidthDp))
        const val MAX_WORKERS = 16
        const val MIN_CACHE_MB = 256
        const val MAX_CACHE_MB = 10_240
        const val DEFAULT_CACHE_MB = 2_048
        /** The slider moves in steps of this many MB. */
        const val CACHE_STEP_MB = 256
    }
}

class AppPrefs private constructor(context: Context) {
    private val file = File(context.filesDir, "app_settings.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    init { keep() }

    private fun keep() { LabStore.keepVersions = _settings.value.projectVersions.coerceIn(LabStore.MIN_VERSIONS, LabStore.MAX_VERSIONS) }

    private fun load(): AppSettings = SafeFile.read(file) { json.decodeFromString<AppSettings>(it) } ?: AppSettings()

    private val waiting = java.util.concurrent.atomic.AtomicBoolean()

    @Synchronized
    fun update(change: (AppSettings) -> AppSettings) {
        _settings.update(change)
        keep()
        // stored in the background, once for many changes in a row: making sure of it takes a moment, a dragged panel would stutter
        if (waiting.compareAndSet(false, true)) writer.schedule({
            waiting.set(false)
            runCatching { SafeFile.store(file, json.encodeToString(_settings.value)) }
        }, 200, java.util.concurrent.TimeUnit.MILLISECONDS)
    }

    /** Puts [s] in place of all settings (a restored backup). */
    fun replace(s: AppSettings) = update { s }

    companion object {
        @Volatile private var instance: AppPrefs? = null
        private val writer = java.util.concurrent.Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "settings").apply { isDaemon = true } }

        fun get(context: Context): AppPrefs =
            instance ?: synchronized(this) { instance ?: AppPrefs(context.applicationContext).also { instance = it } }
    }
}
