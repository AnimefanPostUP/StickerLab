package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.graphics.Color
import com.subspace.stickerlab.data.squishNow
import android.graphics.Matrix
import android.graphics.PointF

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.anim.GifExport
import com.subspace.stickerlab.anim.GpuFx
import com.subspace.stickerlab.anim.MatrixMath
import com.subspace.stickerlab.anim.SceneEval
import com.subspace.stickerlab.anim.ImageCache
import com.subspace.stickerlab.anim.ImagePrep
import com.subspace.stickerlab.data.Anchor
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.AnchorRef
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppPrefs
import com.subspace.stickerlab.data.ClipEntry
import com.subspace.stickerlab.data.ClipKind
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ElementPivot
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.BoneKey
import com.subspace.stickerlab.data.BoneAnim
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.Ids
import com.subspace.stickerlab.data.LabClipboard
import com.subspace.stickerlab.data.EditHistory
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.LinkKind
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.PathPoint
import com.subspace.stickerlab.data.Prefab
import com.subspace.stickerlab.data.PrefabKind
import com.subspace.stickerlab.data.PrefabRepository
import com.subspace.stickerlab.data.Prefabs
import com.subspace.stickerlab.data.BundleSettings
import com.subspace.stickerlab.data.BundleTarget
import com.subspace.stickerlab.data.PropLink
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicIntegerArray
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicReferenceArray
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.min

/** What a tap on the preview places while the anchor mode is on. */
data class Placing(
    val kind: Kind,
    /** Anchor id, property path of an effect's anchor, or element id. */
    val id: String,
    val label: String,
) {
    /** ELEMENT = move, ELEMENT_ROTATE / ELEMENT_SCALE = turn / size the element by dragging around its center. */
    /** PATH_POINT: id = "elementId#index"; RECORD: drag to record the element's movement. */
    /** ELEMENT_FREE = free transform: one finger moves, two fingers move, turn and scale. */
    enum class Kind { ANCHOR, EFFECT_ANCHOR, ELEMENT, ELEMENT_ROTATE, ELEMENT_SCALE, ELEMENT_FREE, PATH_POINT, PATH_HANDLE, RECORD, PIVOT,
        /** A force field's place: id = "elementId/fieldId". */
        FIELD;
        val isElement get() = this == ELEMENT || this == ELEMENT_ROTATE || this == ELEMENT_SCALE || this == ELEMENT_FREE
        /** Placing this needs the anchors on the preview. */
        val showsAnchors get() = this == ANCHOR || this == EFFECT_ANCHOR
    }
}

/** Marks drawn over the preview (frame coordinates 0..1). */
/** A frame debugger picture ([EditorViewModel.runFrameDebug]): frame [index] up to [upTo]; [times] = ns per element drawn, in order. */
/** The node editor's pictures: a still per node id, and the selected node's bigger one (a loop, or one frame). */
/** The add-effect menu opened from an Effects node: it adds there (element, Node effect, node). */
data class StackTarget(val elId: String, val modId: String, val node: String)

data class NodeThumbView(
    val stills: Map<String, androidx.compose.ui.graphics.ImageBitmap> = emptyMap(),
    val live: Pair<String, com.subspace.stickerlab.anim.FrameStrip>? = null,
    /** The lowest and highest value of the nodes that give numbers or vectors, as text ([com.subspace.stickerlab.anim.NodeRanges]). */
    val ranges: Map<String, String> = emptyMap(),
)

class FrameDebug(val image: androidx.compose.ui.graphics.ImageBitmap, val times: Map<String, Long>, val upTo: String?, val index: Int, val totalNs: Long, val upToFx: String? = null)

data class Overlay(
    val anchors: List<AnchorMark> = emptyList(),
    /** Selected element: its four corners (closed outline) and its center. */
    val selection: List<Pair<Float, Float>> = emptyList(),
    val selectionCenter: Pair<Float, Float>? = null,
    /** The selected element's transform box (null = nothing selected that can be moved). */
    val box: BoxMark? = null,
    /** The selected particle system's emitter. */
    val emitter: EmitterMark? = null,
    /** Effect anchors of the selected element (own points). */
    val pivots: List<AnchorMark> = emptyList(),
    /** Empties (invisible placeholders): their origin and axes. */
    val empties: List<EmptyMark> = emptyList(),
    /** Selected element inside another one: line from the parent's origin to the element. */
    val parentLine: List<Pair<Float, Float>> = emptyList(),
    /** The selected element's bone system (Bend / Jiggle). */
    val boneSystem: BoneMarks? = null,
    /** The selected element's path as it moves along it (a polyline), and its curve handles (point → handle). */
    val pathLine: List<Pair<Float, Float>> = emptyList(),
    val handleLines: List<Pair<Pair<Float, Float>, Pair<Float, Float>>> = emptyList(),
    /** The selected element's force fields: their reach and the way they blow (polylines). */
    val fieldLines: List<List<Pair<Float, Float>>> = emptyList(),
    /** What the noise does to the selected system's particles (frame 0..1). */
    val noise: List<NoiseMark> = emptyList(),
)

/** One particle's way without the noise ([calm]) and with it ([real]), and where it is now on both. */
class NoiseMark(val calm: List<Pair<Float, Float>>, val real: List<Pair<Float, Float>>, val calmNow: Pair<Float, Float>, val realNow: Pair<Float, Float>)

/** An Empty on the preview: origin ([x], [y]) and the ends of its local X / Y axes. */
/** Bone tool: what a drag on the preview does. */
enum class BoneMode(val label: String) {
    /** Add (tap or drag out of the box), move, select and delete joints. */
    BONES("Bones"),
    /** Draw a line across bones to cut them, or ([BoneTool.connect]) join two joints by a new bone. */
    CUT("Connect"),
    /** Paint values onto the bones. */
    BRUSH("Brush"),
    /** Tap a bone, set its values with sliders. */
    WIRE("Wires"),
    /** Paint the picture's weights: how much each bone carries each spot (painted weights only). */
    WEIGHT("Weight"),
    /** Keyframes: pose the bones over the loop (the view shows the animated pose, with a timeline). */
    ANIMATE("Animate"),
    /** Draw around parts of the picture that are less soft ([com.subspace.stickerlab.data.StiffPart]). */
    PARTS("Area"),
    /** Draw cuts into the picture: they act like a transparent gap ([com.subspace.stickerlab.data.CutLine]). */
    SPLIT("Cuts"),
    /** Grid physics: the picture as a net of points the bones hold ([com.subspace.stickerlab.anim.GridPhysics]). */
    GRID("Grid"),
}

/** What the bone brush paints; [LIMIT] only while the effect's angle limits are on. */
enum class BrushChannel(val label: String) { STIFFNESS("Stiffness"), SPRING("Springiness"), STRETCH("Stretch"), SQUISH("Squish"), LIMIT("Limit") }

/**
 * The values the brush paints, in the rail's order: [BoneTool.channel] and the ones held in with it;
 * Limit only when the effect has limits ([limits]), Stiffness when nothing else is left.
 */
fun BoneTool.brushChannels(limits: Boolean): List<BrushChannel> =
    BrushChannel.entries.filter { (it == channel || it in moreChannels) && (it != BrushChannel.LIMIT || limits) }
        .ifEmpty { listOf(BrushChannel.STIFFNESS) }

/** Brush, set: the value [c] is painted toward. */
fun BoneTool.targetOf(c: BrushChannel): Float = targets[c] ?: target

/** Tap: paint only [c]. */
fun BoneTool.pickChannel(c: BrushChannel) = copy(channel = c, moreChannels = emptySet())

/** Hold: [c] painted too, or not any more (the last one stays). */
fun BoneTool.toggleChannel(c: BrushChannel, limits: Boolean): BoneTool {
    val now = brushChannels(limits)
    if (c !in now) return copy(moreChannels = moreChannels + c)
    if (now.size == 1) return this
    val rest = now - c
    return copy(channel = rest.first(), moreChannels = (rest - rest.first()).toSet())
}

/** How the brush changes a value: up / down by its strength, or toward a target value. */
enum class BrushOp(val label: String) { RELATIVE("Add"), SET("Set") }

/** Area mode, what a line drawn does: a new area, more of the picked one, or less of it. */
enum class AreaDraw(val label: String) { NEW("New"), ADD("Add"), REMOVE("Remove") }

/** An area marked with the lasso as it is drawn over the preview (frame 0..1): its lines (adding or cutting) and color. */
class AreaMark(val lines: List<Pair<List<Pair<Float, Float>>, Boolean>>, val color: Int, val selected: Boolean, val strong: Boolean = false)

/** A point of the picked area's outline that can be dragged (frame 0..1): point [index] of its line [line]; [selected] = its two handles show. */
class CurveMark(val line: Int, val index: Int, val at: com.subspace.stickerlab.anim.CurvePoint, val selected: Boolean)

/** The bone tool on the preview (Bend / Jiggle): editing [elementId]'s joints and bones. */
data class BoneTool(
    val elementId: String,
    val mode: BoneMode = BoneMode.BONES,
    val channel: BrushChannel = BrushChannel.STIFFNESS,
    /** Brush: further values painted at the same time (held in the rail), besides [channel]. */
    val moreChannels: Set<BrushChannel> = emptySet(),
    /** Brush, relative: true = more (stiffer / springier / more room), false = less. */
    val more: Boolean = true,
    val selectedJoint: String? = null,
    /** Cut mode: join joints instead of cutting bones. */
    val connect: Boolean = false,
    /** Brush strength 0..1: how much one stroke changes (relative) or how close it gets to the target (set). */
    val strength: Float = 0.5f,
    val op: BrushOp = BrushOp.RELATIVE,
    /** Brush, set: the value painted toward (0..1); Weight mode, and bone values without their own ([targets]). */
    val target: Float = 0.5f,
    /** Brush, set: each bone value's own target (one slider each when several are painted at once). */
    val targets: Map<BrushChannel, Float> = emptyMap(),
    /** Wire mode: the bone being edited. */
    val selectedBone: String? = null,
    /** Lock: the bone system shown and edited in its rest pose (else the simulated one: drag the physics handle). */
    val locked: Boolean = false,
    /** Brush / Weight: the brush radius (frame units). */
    val radius: Float = BRUSH_RADIUS,
    /** Weight mode: how a stroke changes the weights, and the bone painted ("" = the body). */
    val weightOp: com.subspace.stickerlab.anim.WeightOp = com.subspace.stickerlab.anim.WeightOp.ADD,
    val weightBone: String? = null,
    /** Weight mode: paint only the part of the picture under the brush (not over or across transparent gaps). */
    val visibleOnly: Boolean = true,
    /** Weight mode: how strong the brush is from its rim (0) to its center (1), and whether that is being edited. */
    val falloff: com.subspace.stickerlab.data.TimeCurve = com.subspace.stickerlab.anim.BrushFalloff.SMOOTH,
    val falloffOpen: Boolean = false,
    /** Weight mode: how opaque a spot has to be to count as picture (share of the most opaque one). */
    val cutAt: Float = 0.25f,
    /** Brush / Weight: a line drawn around parts instead of a brush. */
    val lasso: Boolean = false,
    /** Weight mode, lasso: what it does to the part, and how much of it (0..1). */
    val lassoOp: com.subspace.stickerlab.anim.LassoOp = com.subspace.stickerlab.anim.LassoOp.PIECE,
    val lassoAmount: Float = 1f,
    /** Area mode: what the next area is set to, and which of an area's sliders show: 0 its shape, 1 its bone values, 2 its grid values. */
    val nextPart: com.subspace.stickerlab.data.StiffPart = com.subspace.stickerlab.data.StiffPart.NEW,
    val areaTab: Int = 0,
    /** Bones mode: what each bone carries is colored in. */
    val showPull: Boolean = false,
    /** Area mode: the stiff part being edited. */
    val selectedPart: String? = null,
    val areaDraw: AreaDraw = AreaDraw.NEW,
    /** Area mode: the point of the picked area's outline whose handles show (its line, its place in it). */
    val curvePoint: Pair<Int, Int> = 0 to 0,
    /** Tune: the bones joined to the picked ones follow what is set, in part ([tuned]). */
    val spread: Boolean = false,
    /** How many joints far. */
    val spreadReach: Int = 2,
    /** The part of the Grid physics whose slider is being dragged. */
    val netPart: NetPart? = null,
    /** Picking bones with a line drawn around them ([pickDraw]: instead of the ones picked, or them too, or not them); [pickWhole] = both joints have to be inside, else one is enough. */
    val pickLasso: Boolean = false,
    val pickDraw: AreaDraw = AreaDraw.NEW,
    val pickWhole: Boolean = false,
    /** Every lasso: its corners are set one by one ([lassoPoints], frame 0..1, those set so far) instead of drawn in one go. */
    val pointLasso: Boolean = false,
    val lassoPoints: List<Pair<Float, Float>> = emptyList(),
    /** Going on along the connected bones stops where others branch off (else at the end). */
    val pickToBranch: Boolean = false,
    /** Cuts mode: the cut picked, and whether the next one is straight from where the finger goes down to where it is let go. */
    val selectedCut: String? = null,
    val straightCut: Boolean = false,
    /** Weight mode: every bone in its own color (else the painted bone as a heat map, blue little, red high). */
    val boneColors: Boolean = true,
    /** Animate mode: recording. Bones can be grabbed; every bone the drag changes gets a keyframe at the playhead. */
    val record: Boolean = false,
    /** Animate mode: how a grabbed bone moves. */
    val moveTool: com.subspace.stickerlab.anim.BoneMove = com.subspace.stickerlab.anim.BoneMove.LOCKED,
    /** Animate mode: the keyframe being edited (of [selectedBone]). */
    val selectedKey: String? = null,
    /** Several bones / areas are picked at once: a tap adds one or lets it go ([bones], [parts]). */
    val multi: Boolean = false,
    val pickedBones: Set<String> = emptySet(),
    val pickedParts: Set<String> = emptySet(),
) {
    /** Bones and areas can be picked here, one or several. */
    val picks: Boolean get() = mode == BoneMode.BONES || mode == BoneMode.WIRE || mode == BoneMode.PARTS
    /** A tap picks bones to set their values: Tune, and Bones mode while several are picked (else it places joints). */
    val picksBones: Boolean get() = mode == BoneMode.WIRE || mode == BoneMode.BONES && multi
    /** The bones being edited, and the one whose values show (the last picked). */
    val bones: Set<String> get() = if (multi) pickedBones else setOfNotNull(selectedBone)
    /** A lasso is drawn now ([weights] = painted weights are on), and with set corners. */
    fun setsPoints(weights: Boolean): Boolean = pointLasso && when (mode) {
        BoneMode.PARTS -> true
        BoneMode.BRUSH -> lasso
        BoneMode.WEIGHT -> lasso && weights
        else -> picksBones && pickLasso
    }
    val bone: String? get() = if (multi) pickedBones.lastOrNull() else selectedBone
    /** The areas being edited, and the one whose values show. */
    val parts: Set<String> get() = if (multi) pickedParts else setOfNotNull(selectedPart)
    val part: String? get() = if (multi) pickedParts.lastOrNull() else selectedPart

    /** Several at once from now on, starting with what is picked (in Bones mode nothing was). */
    fun startMulti() = if (multi) this else copy(
        multi = true, pickedBones = if (mode == BoneMode.BONES) emptySet() else setOfNotNull(selectedBone), pickedParts = setOfNotNull(selectedPart),
    )
    /** Everything let go, one at a time again. */
    fun discardPicks() = copy(multi = false, pickedBones = emptySet(), pickedParts = emptySet(), selectedBone = null, selectedPart = null)
    fun tapBone(id: String?) = if (!multi) copy(selectedBone = id) else if (id == null) this else copy(pickedBones = if (id in pickedBones) pickedBones - id else pickedBones + id)
    /** The bones [ids] picked as [how] says. */
    fun pick(ids: Collection<String>, how: AreaDraw) = startMulti().let { t ->
        t.copy(pickedBones = when (how) { AreaDraw.NEW -> ids.toSet(); AreaDraw.ADD -> t.pickedBones + ids; AreaDraw.REMOVE -> t.pickedBones - ids.toSet() })
    }
    fun tapPart(id: String?) = if (!multi) copy(selectedPart = id, curvePoint = if (id == selectedPart) curvePoint else 0 to 0) else if (id == null) this else copy(pickedParts = if (id in pickedParts) pickedParts - id else pickedParts + id)
}

/** [CANCEL]: a second finger came (to zoom or pan): what the stroke did is taken back, a tap does nothing. */
enum class BoneEvent { DOWN, MOVE, UP, CANCEL }

/** What of the Grid physics is shown on the net, each in the color of its slider. */
enum class NetPart(val color: Color?) {
    /** The lines, the outline, the dots, the rings around them, a glow around the bones (null: the theme's color). */
    SOLID(Color(0xFF29B6F6)), EDGE(Color(0xFFFF80AB)), SQUISH(Color(0xFFFF1744)), BOUNCE(Color(0xFFF9A825)), BONES(null),
}

/**
 * A net drawn over the preview (frame 0..1): its [lines] (from x, y to x, y), how firmly each holds and how firm an outer skin it is
 * part of (0 = none); its [points] (x, y), how far each falls behind ([give]) and how long it swings; how far apart they are
 * ([step]); how much it turns each bone, by id. Values 0..1.
 */
class NetMark(
    val lines: FloatArray, val hold: FloatArray, val skin: FloatArray, val points: FloatArray, val give: FloatArray, val swing: FloatArray, val step: Float,
    val pull: Map<String, Float>,
)

/** The bone system drawn over the preview (frame 0..1). */
data class BoneMarks(
    val joints: List<JointMark>,
    val bones: List<BoneMark>,
    /** The bone tool is open (else only a faint hint of the bones). */
    val editing: Boolean,
    /** Brush stroke: where the finger is, and the brush radius (frame units). */
    val finger: Pair<Float, Float>? = null,
    val radius: Float = 0f,
    val mode: BoneMode = BoneMode.BONES,
    /** The angle limits are what is being edited (brush on Limit, or Wire): wedges drawn strong. */
    val limitsStrong: Boolean = false,
    /** Connect: the line from the joint being joined to the finger (or the joint waiting for a second tap). */
    val link: Pair<Pair<Float, Float>, Pair<Float, Float>>? = null,
    /** The element with the bones's own picture, drawn faint where it is outside the frame (so its whole bone system can be edited). */
    val ghost: BoneGhost? = null,
    /** The areas marked stiff (Area mode), and the color of the lasso being drawn (ARGB; null = the theme's). */
    val parts: List<AreaMark> = emptyList(),
    /** Grid physics: the net over the picture. */
    val net: NetMark? = null,
    /** Of it, what is being set right now: the rest is faint. */
    val netPart: NetPart? = null,
    val lassoColor: Int? = null,
    /** The points of the picked area's outline ([BoneTool.curvePoint]). */
    val curve: List<CurveMark> = emptyList(),
    /** The lasso being drawn. */
    val lasso: List<Pair<Float, Float>> = emptyList(),
    /** Its corners are set one by one: they show. */
    val lassoCorners: Boolean = false,
    /** It is a cut being drawn (an open line). */
    val cutting: Boolean = false,
    /** The cuts in the picture, and whether each is the one picked. */
    val cuts: List<Pair<List<Pair<Float, Float>>, Boolean>> = emptyList(),
    /** Weight mode: the painted weights as a colored picture over the element. */
    val weights: BoneGhost? = null,
)

/** A picture and where it is: [matrix] maps its pixels to the frame (0..1). */
class BoneGhost(val image: androidx.compose.ui.graphics.ImageBitmap, val matrix: FloatArray)
/** How far a bone may turn: a wedge at its root joint (frame units, degrees clockwise from +x), [limit] 0..1. */
data class LimitArc(val cx: Float, val cy: Float, val start: Float, val sweep: Float, val r: Float, val limit: Float, val own: Boolean)
data class JointMark(val id: String, val x: Float, val y: Float, val selected: Boolean)
data class BoneMark(
    val x1: Float, val y1: Float, val x2: Float, val y2: Float, val stiffness: Float, val spring: Float, val arc: LimitArc? = null, val selected: Boolean = false,
    val stretch: Float = 0f,
    val squish: Float = 0f,
    /** Weight mode: drawn in its weight color (ARGB); null = the usual yellow to green. */
    val color: Int? = null,
    /** Several are being picked: the picked ones stand out from the others. */
    val strong: Boolean = false,
    /** Its name, shown next to it (selected and "show name" on). */
    val label: String? = null,
    /** Weightless: drawn as a plain thin line. */
    val plain: Boolean = false,
    /** The bone's id (to pick it on the preview). */
    val id: String = "",
)

data class EmptyMark(val x: Float, val y: Float, val ax: Float, val ay: Float, val bx: Float, val by: Float, val selected: Boolean)

/** A saved export: where it is ([uri], [folder]), whether it is a video, and its size. */
/** What the save dialog writes. */
enum class ExportFormat(val label: String, val mime: String) {
    GIF("GIF", "image/gif"), WEBP("WebP", "image/webp"), VIDEO("Video (MP4)", "video/mp4");
    val video: Boolean get() = this == VIDEO
}

data class ExportDone(val uri: Uri, val format: ExportFormat, val folder: String, val kb: Long) {
    val video: Boolean get() = format.video
}

data class AnchorMark(val id: String, val name: String, val x: Float, val y: Float, val color: Int, val selected: Boolean)

/** Bone tool: joint hit radius, brush radius (frame units) and brush strength per touch event. */
const val HIT = 0.05f
/** Bones mode: a tap this far from every joint makes a new one (a drag still grabs one from [HIT] away). */
const val JOINT_ROOM = 0.03f

/** How long a finger rests on a bone or an area until several can be picked. */
private const val HOLD_MS = 450L
const val BRUSH_RADIUS = 0.07f
const val BRUSH_STEP = 0.12f

/**
 * One brush dab on bone [b] ([falloff] 1 at the brush's center … 0 at its rim). Relative: up or
 * down by the strength; Set: that much of the way to the target. [globalLimit] = the effect's
 * limit (the start for a bone without its own).
 */
fun brushBone(b: Bone, channel: BrushChannel, tool: BoneTool, falloff: Float, globalLimit: Float): Bone {
    val f = falloff.coerceIn(0f, 1f)
    fun paint(v: Float, lo: Float): Float = when (tool.op) {
        BrushOp.RELATIVE -> v + BRUSH_STEP * tool.strength * f * (if (tool.more) 1f else -1f)
        BrushOp.SET -> v + (tool.targetOf(channel).coerceIn(lo, 1f) - v) * (tool.strength * f * 0.5f).coerceAtMost(1f)
    }.coerceIn(lo, 1f)
    return when (channel) {
        BrushChannel.STIFFNESS -> b.copy(stiffness = paint(b.stiffness, 0f))
        BrushChannel.SPRING -> b.copy(spring = paint(b.spring, 0f))
        // the old shared value stays as the squish when only stretch is painted
        BrushChannel.STRETCH -> b.copy(stretch = paint(b.stretch, 0f), squish = b.squishNow)
        BrushChannel.SQUISH -> b.copy(squish = paint(b.squishNow, 0f))
        BrushChannel.LIMIT -> b.copy(limit = paint(b.limit ?: globalLimit, 0.05f))
    }
}

/** A lasso around bone [b]: value [channel] of it as the brush op says, all at once (Add: by half the strength; Set: that much of the way). */
fun lassoBone(b: Bone, channel: BrushChannel, tool: BoneTool, globalLimit: Float): Bone {
    val k = tool.strength.coerceIn(0f, 1f)
    // (one full brush step of that size)
    return if (tool.op == BrushOp.SET) brushBone(b, channel, tool.copy(strength = 2f * k), 1f, globalLimit)
    else brushBone(b, channel, tool.copy(strength = 0.5f * k / BRUSH_STEP), 1f, globalLimit)
}

/** The Bones effect as a new one starts: with angle limits (a default in its spec would change the projects made without). */
fun newBones(): Effect = Effect.create(EffectType.BEND).let { it.copy(params = it.params + ("limits" to 1f)) }

/** How many joints far [BoneTool.spread] can reach. */
val SPREAD_REACH = 1..10

/** How much of a change to a bone reaches one [step] joints further, with [BoneTool.spread] on up to [reach] joints: less and less, a quarter at the end. */
fun spreadShare(step: Int, reach: Int): Float = if (step !in 1..reach) 0f else Math.pow(0.5, 2.0 * step / maxOf(reach, 2)).toFloat()

/** [channel] of [b] as its slider has it (null: it has no limit of its own). */
fun boneValue(b: Bone, channel: BrushChannel): Float? = when (channel) {
    BrushChannel.STIFFNESS -> b.stiffness
    BrushChannel.SPRING -> b.spring
    BrushChannel.STRETCH -> b.stretch
    BrushChannel.SQUISH -> b.squishNow
    BrushChannel.LIMIT -> b.limit
}

fun withBoneValue(b: Bone, channel: BrushChannel, v: Float): Bone = when (channel) {
    BrushChannel.STIFFNESS -> b.copy(stiffness = v)
    BrushChannel.SPRING -> b.copy(spring = v)
    BrushChannel.STRETCH -> b.copy(stretch = v, squish = b.squishNow)
    BrushChannel.SQUISH -> b.copy(squish = v)
    BrushChannel.LIMIT -> b.copy(limit = v)
}

/**
 * [base] with [channel] of the bones [ids] at [v]; with [spread] the bones that hang together with them move by a part of what
 * [shown] (the one the slider shows) did, up to [reach] joints further ([spreadShare]).
 */
fun tuned(base: BoneSystem, ids: Set<String>, shown: String?, channel: BrushChannel, v: Float, spread: Boolean, reach: Int = 2): BoneSystem =
    tuned(base, ids, shown, v, spread, (if (channel == BrushChannel.LIMIT) 0.05f else 0f)..1f, { boneValue(it, channel) }, reach) { b, x -> withBoneValue(b, channel, x) }

/** What a bone adds to the Grid physics' own values. */
enum class BoneGrid(val get: (Bone) -> Float, val set: (Bone, Float) -> Bone) {
    SOLID({ it.gridHold }, { b, v -> b.copy(gridHold = v) }),
    EDGE({ it.gridSkin }, { b, v -> b.copy(gridSkin = v) }),
    PULL({ it.gridPull }, { b, v -> b.copy(gridPull = v) }),
    SQUISH({ it.gridSquish }, { b, v -> b.copy(gridSquish = v) }),
    BOUNCE({ it.gridBounce }, { b, v -> b.copy(gridBounce = v) }),
}

/** The same for any value of a bone, kept within [range]. */
fun tuned(base: BoneSystem, ids: Set<String>, shown: String?, v: Float, spread: Boolean, range: ClosedFloatingPointRange<Float>, get: (Bone) -> Float?, reach: Int = 2, set: (Bone, Float) -> Bone): BoneSystem {
    val by = if (!spread) 0f else base.bone(shown)?.let(get)?.let { v - it } ?: 0f
    val steps = if (by == 0f) emptyMap() else base.stepsFrom(ids)
    return base.copy(bones = base.bones.map { b ->
        if (b.id in ids) return@map set(b, v)
        val share = steps[b.id]?.let { spreadShare(it, reach) }?.takeIf { it > 0f } ?: return@map b
        val was = get(b) ?: return@map b
        set(b, (was + by * share).coerceIn(range))
    })
}

/** Samples of a recorded movement (evenly over its time). */
const val RECORD_SAMPLES = 64

/** Where a dragged hierarchy row lands relative to the row under the finger. */
enum class DropZone { ABOVE, INTO, BELOW }

data class EditorUi(
    val loaded: Boolean = false,
    val doc: AnimDoc = AnimDoc(),
    val title: String = "",
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val exporting: Boolean = false,
    /** Cancelled, its last frame still being drawn. */
    val exportStopping: Boolean = false,
    /** The current frame is being rendered to a PNG (the camera button). */
    val snapping: Boolean = false,
    val progress: Float = 0f,
    /** A video being made: frames rendered and frames written so far (null = a GIF). */
    val videoProgress: com.subspace.stickerlab.anim.VideoExport.Progress? = null,
    /** Last saved GIF (gallery), for the share button. */
    val exportedUri: Uri? = null,
    /** Preview through the camera (its motion and effects, as exported); off = the scene itself. */
    val cameraView: Boolean = false,
    /** A finished save to the gallery: shown in the "saved" popup until closed. */
    val exportDone: ExportDone? = null,
    /** A finished GIF waiting to be handed to the share sheet. */
    val shareUri: Uri? = null,
    val message: String? = null,
    /** The element the tabs edit. */
    val selectedId: String? = null,
    /** Several elements are being selected: these (null = one at a time). */
    val picked: Set<String>? = null,
    /** Of the elements selected together only this kind of effect is listed, element by element ([com.subspace.stickerlab.data.SharedEffects.kindOf]). */
    val fxOnly: String? = null,
    val selectedAnchorId: String? = null,
    /** Anchor mode: what a tap on the preview places (null = off). */
    val placing: Placing? = null,
    /** The bone tool, when open. */
    val boneTool: BoneTool? = null,
    /** The preview shows the selected element alone (with its children). */
    val focusMode: Boolean = false,
    /** The preview shows the mask of this effect (element id, effect id) instead of the scene ([EditorViewModel.maskShown]). */
    val maskView: Pair<String, String>? = null,
    /** The Node effect (element id, effect id) open in the node editor: while it previews a node, the preview shows that alone. */
    val nodeFocus: Pair<String, String>? = null,
    /** The bone picked in the Bones tab's list (its name shows on the preview if it is set to). */
    val selectedBone: String? = null,
    val showAnchors: Boolean = false,
    val importing: Boolean = false,
    /** Effects (ids) open in the Effects tab right now: Performance mode still draws these. */
    val openEffects: Set<String> = emptySet(),
) {
    /** The elements selected together, front first (fewer than two: just [selected]). */
    val several: List<Element> by lazy { if (picked.isNullOrEmpty()) emptyList() else doc.drawOrder().asReversed().filter { it.id in picked }.takeIf { it.size > 1 }.orEmpty() }
    val selected: Element? get() = doc.element(selectedId) ?: doc.elements.lastOrNull { it.kind == ElementKind.IMAGE } ?: doc.elements.lastOrNull()
}

/**
 * Editor state: the scene document with undo / redo (links are re-applied on every change), the
 * live preview (frames rendered on demand on one background thread and cached until the
 * document changes), the hierarchy (images, particle systems, groups), anchors, the clipboard
 * slots and property links, preset thumbnails and GIF export.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EditorViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    val appPrefs = AppPrefs.get(app)
    val prefabRepo = PrefabRepository.get(app)
    val clipboard = LabClipboard.get(app)

    private val _ui = MutableStateFlow(EditorUi())
    val ui: StateFlow<EditorUi> = _ui.asStateFlow()

    private val _frame = MutableStateFlow<ImageBitmap?>(null)
    /** The preview frame on screen. */
    val frame: StateFlow<ImageBitmap?> = _frame.asStateFlow()
    private val _overlay = MutableStateFlow(Overlay())
    val overlay: StateFlow<Overlay> = _overlay.asStateFlow()
    private val _index = MutableStateFlow(0)
    val index: StateFlow<Int> = _index.asStateFlow()
    private val _cachedFrames = MutableStateFlow(BooleanArray(0))
    /** Which preview frames are rendered (cached) already, one flag per frame (shown on the timeline). */
    val cachedFrames: StateFlow<BooleanArray> = _cachedFrames.asStateFlow()

    /** How far the Buffer nodes' passes are (0 to 1), before which no frame can be kept; -1 = none running. */
    private val _buffering = MutableStateFlow(-1f)
    val buffering: StateFlow<Float> = _buffering.asStateFlow()
    /** A project opens paused. */
    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()
    private val _blendFrame = MutableStateFlow<Int?>(null)
    /** The frame the blend menu's pictures show: where it was last paused (never yet: the one on screen when they were first asked for). */
    val blendFrame: StateFlow<Int?> = _blendFrame.asStateFlow()
    private val _rendering = MutableStateFlow(false)
    /** A frame is being drawn and the one on screen is older (a small spinner shows it). */
    val rendering: StateFlow<Boolean> = _rendering.asStateFlow()
    /** Memory and frame times for the performance overlay (null = off, Settings → "Show performance"). */
    private val _perf = MutableStateFlow<PerfStats?>(null)
    val perf: StateFlow<PerfStats?> = _perf.asStateFlow()

    /** The frame debugger's last picture: drawn up to [FrameDebug.upTo], and each element's draw time. */
    private val _frameDebug = MutableStateFlow<FrameDebug?>(null)
    val frameDebug: StateFlow<FrameDebug?> = _frameDebug.asStateFlow()
    private var debugRenderer: FrameRenderer? = null
    private var debugJob: kotlinx.coroutines.Job? = null

    /**
     * Frame debugger: draws the frame shown up to element [upTo] (null = all, with the camera's
     * effects) on its own CPU renderer (nothing kept, so every element's time is its own).
     */
    fun runFrameDebug(upTo: String?, upToFx: String? = null) {
        debugJob?.cancel()
        debugJob = viewModelScope.launch {
            val u = _ui.value
            // drawn up to one of [upTo]'s effects: its later effects switched off (in this copy only)
            val doc = if (upTo == null || upToFx == null) u.doc else u.doc.updateElement(upTo) { e ->
                val k = e.mods.indexOfFirst { it.id == upToFx }
                if (k < 0) e else e.copy(mods = e.mods.mapIndexed { j, m -> if (j > k && m.on) m.copy(on = false) else m })
            }
            val i = _index.value
            val size = previewSize(doc)
            val r = withContext(renderThread) {
                runCatching {
                    val rr = debugRenderer?.takeIf { it.size == size } ?: FrameRenderer(size, allowGpu = false).also { debugRenderer = it }
                    val t0 = System.nanoTime()
                    val (bmp, times) = rr.debugRender(previewCache, doc, i, doc.output.frames, upTo, u.cameraView)
                    FrameDebug(bmp.asImageBitmap(), times, upTo, i, System.nanoTime() - t0, upToFx)
                }.getOrNull()
            }
            if (r != null) _frameDebug.value = r
        }
    }
    /** The view open in the frame debugger (DebugView). */
    val debugView = MutableStateFlow(0)

    private val _frameTrace = MutableStateFlow<com.subspace.stickerlab.anim.FrameTrace?>(null)
    /** How the frame shown was put together, for the frame debugger's Path, Order and Steps. */
    val frameTrace: StateFlow<com.subspace.stickerlab.anim.FrameTrace?> = _frameTrace.asStateFlow()

    private val _debugStep = MutableStateFlow<Int?>(null)
    /** The step of [frameTrace] shown large in the preview, with its details. */
    val debugStep: StateFlow<Int?> = _debugStep.asStateFlow()
    fun pickDebugStep(no: Int?) { _debugStep.value = no }

    /** Draws the frame shown as [runFrameDebug] does and writes down how; the preview shows it, or its step [pick]. */
    fun runFrameTrace(pick: Int?) {
        debugJob?.cancel()
        debugJob = viewModelScope.launch {
            val u = _ui.value
            val i = _index.value
            val size = previewSize(u.doc)
            val trace = com.subspace.stickerlab.anim.FrameTrace(pick = pick ?: -1, pickSize = size)
            val r = withContext(renderThread) {
                runCatching {
                    val rr = debugRenderer?.takeIf { it.size == size } ?: FrameRenderer(size, allowGpu = false).also { debugRenderer = it }
                    val t0 = System.nanoTime()
                    val bmp = rr.traceRender(previewCache, u.doc, i, u.doc.output.frames, u.cameraView, trace)
                    FrameDebug((trace.picked ?: bmp).asImageBitmap(), emptyMap(), null, i, System.nanoTime() - t0)
                }.getOrNull()
            }
            if (r != null) { _frameDebug.value = r; _frameTrace.value = trace }
        }
    }
    private val perfMeter = PerfMeter()
    private var perfJob: Job? = null
    /** The preview frame being drawn in the background (the loop does not wait for it). */
    private var drawing: Job? = null
    private var drawingSince = 0L
    /** Counts frames put on screen: a frame drawn in the background is dropped when a newer one came first. */
    private var shownStamp = 0L
    private val _sourceImage = MutableStateFlow<ImageBitmap?>(null)
    /** The selected image as imported (shown while picking a key color). */
    val sourceImage: StateFlow<ImageBitmap?> = _sourceImage.asStateFlow()
    /** Animated prefab thumbnails by prefab id. */
    private val _thumbs = MutableStateFlow<Map<String, com.subspace.stickerlab.anim.FrameStrip>>(emptyMap())
    val thumbs: StateFlow<Map<String, com.subspace.stickerlab.anim.FrameStrip>> = _thumbs.asStateFlow()

    /** Live previews of every effect type on the selected image (the add-effect menu). */
    private val _effectThumbs = MutableStateFlow<Map<EffectType, com.subspace.stickerlab.anim.FrameStrip>>(emptyMap())
    val effectThumbs: StateFlow<Map<EffectType, com.subspace.stickerlab.anim.FrameStrip>> = _effectThumbs.asStateFlow()
    /** Live previews of the motions to add (Add motion menu), by motion name. */
    private val _motionThumbs = MutableStateFlow<Map<String, com.subspace.stickerlab.anim.FrameStrip>>(emptyMap())
    val motionThumbs: StateFlow<Map<String, com.subspace.stickerlab.anim.FrameStrip>> = _motionThumbs.asStateFlow()
    private var motionThumbKey: String? = null
    private var motionThumbJob: kotlinx.coroutines.Job? = null
    private var effectThumbKey: String? = null
    private var effectThumbJob: Job? = null
    /** The menu previews drawn on the selected image so far (the rest show the cached logo previews). */
    private val effectLive = java.util.concurrent.ConcurrentHashMap.newKeySet<EffectType>()
    /** Settings: the add menus show only the cached (logo) previews, nothing drawn on the image. */
    @Volatile private var cachedEffectsOnly = true
    @Volatile private var cachedMotionsOnly = false
    private val motionLive = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val _imageThumbs = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    /** Small pictures of the project's images (hierarchy). */
    val imageThumbs: StateFlow<Map<String, ImageBitmap>> = _imageThumbs.asStateFlow()
    private val _layerPreviews = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    /**
     * A still of each element as it looks (hierarchy rows): drawn alone with its effects; a
     * image, text or shape centered, a background filling the frame, a folder, Empty or FX
     * bundle with what is inside it. Kinds that draw nothing (fake motion / time) have none.
     */
    val layerPreviews: StateFlow<Map<String, ImageBitmap>> = _layerPreviews.asStateFlow()
    /** What each preview was drawn from (redrawn only when that changes). */
    private val layerPreviewKeys = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private var layerPreviewJob: Job? = null

    private var dir: File? = null
    private var projectId = ""
    /** Full-size pictures (export) and preview-size ones, by file name. */
    @Volatile private var images: Map<String, Bitmap> = emptyMap()
    @Volatile private var previews: Map<String, Bitmap> = emptyMap()
    @Volatile private var imagesVersion = 0
    private val history = ArrayList<AnimDoc>()
    private var historyPos = -1

    // preview rendering: one thread, so the renderer's bitmaps are never shared; its own (a view
    // of IO), so it never waits behind work on Dispatchers.Default
    private val renderThread = Dispatchers.IO.limitedParallelism(1)
    /** Where the ahead workers draw (see [com.subspace.stickerlab.anim.ParallelFrames.workerThreads]). */
    // no cap here: the worker count (automatic, or the custom one from the settings) limits it
    private val aheadThreads = com.subspace.stickerlab.anim.ParallelFrames.workerThreads(Int.MAX_VALUE)
    private var rendererSize = PREVIEW
    private var renderer = liveRenderer(rendererSize)
    private val previewCache = ImageCache({ images }) { el -> previewEdge(el) }
    private val VARIANT_THUMB = 128
    /**
     * The preview frames of one document, as rendered so far (on demand and ahead of playback).
     * All [n] frames are kept when they fit ([window] = [n]); for longer loops only the [window]
     * frames ahead of the playhead (a sliding look-ahead, see [renderAhead]).
     */
    private class FrameCache(doc: AnimDoc, val version: Int, val cam: Boolean, val gpu: Boolean, val n: Int, val window: Int) {
        /** The document drawn; a newer one that draws the same ([drawsSame]) takes its place, its frames kept. */
        @Volatile var doc: AnimDoc = doc
            private set
        val frames = AtomicReferenceArray<ImageBitmap?>(n)
        /** Frames a look-ahead worker is rendering (1), so no two render the same one. */
        val claimed = AtomicIntegerArray(n)
        val windowed: Boolean get() = window < n
        /** The cache shown before with the most frames: those the edit left as they were are taken from it ([takeUnchanged]). */
        @Volatile var from: FrameCache? = null
        fun drawn() = (0 until n).count { frames.get(it) != null }
        /** The frames repeat after this many ([com.subspace.stickerlab.anim.LoopPeriod]); n = they do not. */
        @Volatile var period = n
        /** Keeps [img] as frame [i] and as every frame that looks the same ([keep]: which to fill). */
        fun put(i: Int, img: ImageBitmap, keep: (Int) -> Boolean) {
            var j = i % period
            while (j < n) {
                if (j == i || keep(j)) frames.compareAndSet(j, null, img)
                j += period
            }
        }
        /** Frame [i] is kept while the playhead is at [at]: at it or within the window ahead of it. */
        fun keeps(i: Int, at: Int) = !windowed || (i - at).mod(n) <= window
        fun matches(d: AnimDoc, v: Int, c: Boolean, g: Boolean): Boolean {
            if (version != v || cam != c || gpu != g) return false
            val cur = doc
            if (cur === d || cur == d) return true
            if (!drawsSame(cur, d)) return false
            doc = d
            return true
        }

        /**
         * True when [a] and [b] differ at most in output settings the preview does not draw with
         * (export size, colors, dithering, quality, alpha clip, matte, timing locks): of the output, only the
         * frame count reaches the renderer. Changing the export resolution keeps every drawn frame.
         */
        private fun drawsSame(a: AnimDoc, b: AnimDoc): Boolean =
            a.output.frames == b.output.frames && a.output != b.output && a.copy(output = b.output) == b
    }
    /** Live preview render times (logged as "StickerLabPerf" to compare GPU / CPU rendering). */
    private var perfNanos = 0L
    private var perfCount = 0

    /** The fast-path settings the kept preview frames were drawn with. */
    private var drawnFast = com.subspace.stickerlab.anim.GpuFast.on to com.subspace.stickerlab.anim.GpuFast.approximate

    init {
        // the hierarchy previews follow the document (and the pictures)
        viewModelScope.launch {
            var last: AnimDoc? = null
            var lastImages = -1
            _ui.collect { u ->
                if (!u.loaded || (u.doc === last && imagesVersion == lastImages)) return@collect
                last = u.doc; lastImages = imagesVersion
                requestLayerPreviews(u.doc)
            }
        }
        // the blend menu's pictures follow the playhead only while it is paused
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(_index, _playing) { _, _ -> }.collect { if (!_playing.value) _blendFrame.value = _index.value }
        }
        // the GPU rendering switch (Settings); cached frames are redrawn with the new setting
        viewModelScope.launch {
            appPrefs.settings.collect { s ->
                // switched on (again): a GPU that failed earlier this session gets another try
                if (s.gpuEffects && !GpuFx.enabled) { GpuFx.rearm(); com.subspace.stickerlab.anim.LayerCache.rearm() }
                GpuFx.enabled = s.gpuEffects
                com.subspace.stickerlab.anim.CpuTry.enabled = s.cpuTriedEffects
                if (!s.gpuEffects) com.subspace.stickerlab.anim.LayerCache.clear()
                // Finished preview frames get a fixed share; each cache is then bounded by its actual resolution.
                frameBytes = s.cacheBytes / FRAME_SHARE
                com.subspace.stickerlab.anim.LayerCache.setLimit(s.cacheBytes - frameBytes)
                showPerf(s.showPerf)
                cachedEffectsOnly = !s.effectPreviewsOnImage
                cachedMotionsOnly = s.cachedMotionPreviews
                com.subspace.stickerlab.anim.LayerCache.ramSaver = s.ramSaver
                com.subspace.stickerlab.anim.LayerHistory.combineAround = s.combineAround
                if (s.exactPreview != com.subspace.stickerlab.anim.ShaderChain.preview) {
                    com.subspace.stickerlab.anim.ShaderChain.preview = s.exactPreview
                    // frames and layers drawn the other way are drawn again
                    previewCache.clear()
                    com.subspace.stickerlab.anim.LayerCache.clear()
                    imagesVersion++
                }
                if (s.fastGpu to s.fastApproximate != drawnFast) {
                    drawnFast = s.fastGpu to s.fastApproximate
                    com.subspace.stickerlab.anim.GpuFast.set(s.fastGpu, s.fastApproximate)
                    // drawn again the other way, so a difference shows at once
                    com.subspace.stickerlab.anim.LayerCache.clear()
                    imagesVersion++
                }
                stepped = s.steppedRendering
                val every = s.playEvery.coerceAtLeast(1)
                if (every != playEvery) {
                    playEvery = every
                    // the frames now wanted that are missing
                    withContext(Dispatchers.Main) { frameCache?.let(::renderAhead) }
                }
                val wc = s.workerCount.coerceAtLeast(0)
                if (wc != com.subspace.stickerlab.anim.ParallelFrames.custom) {
                    com.subspace.stickerlab.anim.ParallelFrames.custom = wc
                    // the ahead workers are made again with the new count
                    synchronized(this@EditorViewModel) { aheadRendererList = emptyList() }
                }
            }
        }
        // no home screen previews while editing (made when the editor closes)
        com.subspace.stickerlab.anim.PreviewGifs.pause(true)
        // kept GPU layers: let go when Android runs short of memory
        app.registerComponentCallbacks(com.subspace.stickerlab.anim.LayerCache.callbacks)
    }
    @Volatile private var frameCache: FrameCache? = null
    /** Memory for finished preview frames (from the cache memory setting). */
    @Volatile private var frameBytes = 0L
    /**
     * Frame caches of the last documents shown before the current one, most recent last (main
     * thread): undo, redo or a value set back finds its frames still there. Only whole loops.
     */
    private val recentCaches = java.util.ArrayDeque<FrameCache>()
    /** Frames being drawn for the screen right now: workers rendering ahead let them go first. */
    private val liveRenders = AtomicInteger(0)
    /** Renders the rest of the loop ahead of playback after a change (see [renderAhead]). */
    private var ahead: Job? = null
    /** Stepped rendering (Settings): the ahead workers draw every second frame first. */
    @Volatile private var stepped = false
    /** Playback shows every n-th frame of the loop only, and only those are drawn ahead (Settings › Playback frames). */
    @Volatile private var playEvery = 1
    /** The frame played after [i]: the next one shown, the first again at the end of the loop of [n]. */
    private fun nextPlayed(i: Int, n: Int): Int { val e = playEvery; return (i - i % e + e).let { if (it >= n) 0 else it } }
    /** One renderer per render-ahead worker (renderers are not shared between threads). */
    @Volatile private var aheadRendererSize = 0
    @Volatile private var aheadRendererList = emptyList<FrameRenderer>()
    @Synchronized private fun aheadRenderers(size: Int): List<FrameRenderer> {
        if (aheadRendererSize != size || aheadRendererList.isEmpty()) {
            aheadRendererSize = size
            // as many as the free Java heap holds at this size (each needs its own working memory)
            val pf = com.subspace.stickerlab.anim.ParallelFrames
            aheadRendererList = List(if (pf.custom > 0) pf.custom else pf.workers(size).coerceIn(1, AHEAD_WORKERS)) {
                FrameRenderer(size, keepLayers = true, onScreen = true)
            }
        }
        return aheadRendererList
    }
    private var loop: Job? = null
    private var saveJob: Job? = null
    private var exportJob: Job? = null
    private var snapJob: Job? = null
    private var thumbJob: Job? = null

    private fun previewEdge(el: Element) = ceil(previewSize() * el.transform.size * el.transform.maxScale.coerceAtMost(2.5f) * 1.25f).toInt()

    private fun previewSize(doc: AnimDoc): Int = doc.editorSize.coerceIn(EDITOR_MIN_SIZE, EDITOR_MAX_SIZE)
    private fun previewSize(): Int = previewSize(_ui.value.doc)

    private fun previewFrameBytes(size: Int): Long = size.toLong() * size * 4

    /** The frame shown is a first look at Buffer nodes not run yet; -1 = it is not. */
    @Volatile private var draftShown = -1
    /** The last frame whose buffers became final. */
    @Volatile private var draftReady = -1

    /** The renderer of what is shown right now: it does not wait for the Buffer nodes' passes (the workers ahead run them). */
    private fun liveRenderer(size: Int) = FrameRenderer(size, keepLayers = true, onScreen = true).also { it.draftBuffers = true }

    /** Only called on [renderThread], which serializes editor and physics rendering. */
    private fun editorRenderer(size: Int): FrameRenderer {
        if (rendererSize != size) {
            rendererSize = size
            renderer = liveRenderer(size)
        }
        return renderer
    }

    fun load(id: String) {
        if (dir != null) return
        val d = LabStore.dir(ctx, id)
        dir = d
        projectId = id
        viewModelScope.launch {
            var steps: Pair<List<AnimDoc>, Int> = emptyList<AnimDoc>() to -1
            var gone = emptyList<com.subspace.stickerlab.data.Deleted>()
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val doc = LabStore.open(d)
                    // the undo steps from before the project was closed
                    steps = EditHistory.load(d, doc); gone = EditHistory.deleted(d)
                    val names = (LabStore.images(d) + doc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct()
                    val imgs = names.mapNotNull { n -> runCatching { n to LabStore.loadImage(d, n) }.getOrNull() }.toMap()
                    cameraKept = LabStore.cameraView(d)
                    runCatching { LabStore.purgeRemoved(d) }
                    Triple(imgs, doc, LabStore.meta(d))
                }
            }
            r.onSuccess { (imgs, doc, meta) ->
                savedDoc = doc
                deleted.value = gone; savedDeleted = gone
                setImages(imgs)
                history.clear(); history += steps.first; historyPos = steps.second
                val sel = doc.elements.lastOrNull { it.kind == ElementKind.IMAGE }?.id
                _ui.update { it.copy(loaded = true, doc = doc, title = meta.title, selectedId = sel, cameraView = cameraKept) }
                publishHistory()
                updateSourceImage()
                startLoop()
                watchRanges()
                warmProject(doc)
            }.onFailure { e ->
                // nothing is ever saved into a project that did not open
                dir = null
                if (e is LabStore.Broken) broken.value = e else _ui.update { it.copy(message = "Could not open: ${e.message}") }
            }
        }
    }

    /** Set: the project is broken and is not opened; a copy can be ([openRepaired]). */
    val broken = MutableStateFlow<LabStore.Broken?>(null)

    /** Makes a copy of the broken project from what is left of it and gives it to [open]. */
    fun openRepaired(open: (String) -> Unit) {
        val b = broken.value ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { LabStore.repairedCopy(ctx, b.dir.name) } }
                .onSuccess { id -> broken.value = null; open(id) }
                .onFailure { e -> showMessage("Could not make a copy: ${e.message}") }
        }
    }

    private fun setImages(imgs: Map<String, Bitmap>) {
        images = imgs
        previews = imgs.mapValues { (_, b) -> ImagePrep.scaleTo(b, PREVIEW * 2) }
        _imageThumbs.value = previews.mapValues { (_, b) -> ImagePrep.scaleTo(b, 96).asImageBitmap() }
        previewCache.clear()
        imagesVersion++
    }

    private fun updateSourceImage() {
        val el = _ui.value.selected
        _sourceImage.value = el?.takeIf { it.isImage }?.let { previews[it.image] }?.asImageBitmap()
    }

    // ---- editing --------------------------------------------------------------------------

    /** Live change (while dragging): no undo step yet. Links are applied after every change. */
    fun update(f: (AnimDoc) -> AnimDoc) {
        saveWithin()
        _ui.update { it.copy(doc = com.subspace.stickerlab.data.FrameFit.apply(Links.apply(com.subspace.stickerlab.data.LinkedElements.adopt(it.doc, com.subspace.stickerlab.data.Variables.sync(it.doc, spread(it, f(it.doc))))))) }
    }

    /** With several elements selected, an edit of one reaches the others: its place, and (unless they are listed one by one) the effects they share. */
    private fun spread(u: EditorUi, d: AnimDoc): AnimDoc {
        val ids = u.several.map { it.id }.toSet().ifEmpty { return d }
        val moved = u.selectedId?.let { com.subspace.stickerlab.data.SharedEffects.spreadMove(u.doc, d, ids, it) } ?: d
        return if (u.fxOnly != null) moved else com.subspace.stickerlab.data.SharedEffects.spread(u.doc, moved, ids, sharedRule())
    }

    fun sharedRule() = appPrefs.settings.value.let { com.subspace.stickerlab.data.SharedRule(it.sharedFromBottom, it.sharedSameCount, it.sharedSingle) }

    /** Several edits as one undo step. */
    private var gathering = false
    private fun asOne(f: () -> Unit) { gathering = true; try { f() } finally { gathering = false }; commit() }

    /** Ends a change: one undo step (if anything changed) and an autosave. */
    fun commit() {
        if (gathering) return
        val doc = _ui.value.doc
        if (historyPos >= 0 && history[historyPos] == doc) return
        history.getOrNull(historyPos)?.let { was -> EditHistory.gone(was, doc)?.let { deleted.value = (listOf(it) + deleted.value).take(EditHistory.MOST_DELETED) } }
        while (history.size > historyPos + 1) history.removeAt(history.lastIndex)
        history += doc
        if (history.size > MAX_HISTORY) history.removeAt(0)
        historyPos = history.lastIndex
        publishHistory()
        scheduleSave()
    }

    fun edit(f: (AnimDoc) -> AnimDoc) {
        val t0 = System.nanoTime()
        update(f); commit()
        lastEditAt = System.nanoTime()
        if (perfLog) android.util.Log.d("StickerLabPerf", "edit on the main thread: %.1f ms".format((lastEditAt - t0) / 1e6))
    }

    /** Debug timing of edits and playback pauses (adb shell setprop log.tag.StickerLabPerf D). */
    private val perfLog: Boolean get() = android.util.Log.isLoggable("StickerLabPerf", android.util.Log.DEBUG)
    @Volatile private var lastEditAt = 0L
    private var lastShownAt = 0L
    @Volatile private var lastLiveMs = 0.0

    /** Edits the selected element. */
    fun editSel(live: Boolean = false, f: (Element) -> Element) {
        val id = _ui.value.selected?.id ?: return
        if (live) update { it.updateElement(id, f) } else edit { it.updateElement(id, f) }
    }

    fun undo() {
        if (historyPos <= 0) return
        historyPos--
        _ui.update { it.copy(doc = history[historyPos]) }
        bringImages(history[historyPos])
        publishHistory(); scheduleSave(); updateSourceImage()
    }

    fun redo() {
        if (historyPos >= history.lastIndex) return
        historyPos++
        _ui.update { it.copy(doc = history[historyPos]) }
        bringImages(history[historyPos])
        publishHistory(); scheduleSave(); updateSourceImage()
    }

    private fun publishHistory() =
        _ui.update { it.copy(canUndo = historyPos > 0, canRedo = historyPos < history.lastIndex) }

    // ---- prefabs --------------------------------------------------------------------------

    /** Picture for placeholders: the selected image's, else the first one's. */
    private fun placeholderImage(d: AnimDoc, sel: Element?): String? =
        sel?.takeIf { it.isImage && !it.placeholder && it.image.isNotBlank() }?.image
            ?: d.elements.firstOrNull { it.isImage && !it.placeholder && it.image.isNotBlank() }?.image

    // ---- the menus of prefabs, one per kind ---------------------------------------------------

    private val _prefabMenu = MutableStateFlow<PrefabKind?>(null)
    /** The kind whose menu ([PrefabAddPanel]) is open. */
    val prefabMenu: StateFlow<PrefabKind?> = _prefabMenu.asStateFlow()
    fun openPrefabMenu(kind: PrefabKind) { discardTry(); _prefabMenu.value = kind }
    /** Closes it; the prefab tried stays ([keep]) or everything is as it was before it. */
    fun closePrefabMenu(keep: Boolean) {
        triedPrefab()?.let { p ->
            val on = prefabTry?.selected?.let { _ui.value.doc.element(it) }
            if (keep) { keepTry(); showMessage(keptPrefab(p, on)) } else discardTry()
        }
        _prefabMenu.value = null
    }

    private class PrefabTry(val prefab: Prefab, val doc: AnimDoc, val selected: String?)
    /** The prefab being tried, the project before it and what was selected. */
    private var prefabTry: PrefabTry? = null

    fun triedPrefab(): Prefab? = prefabTry?.prefab?.takeIf { _trying.value?.second?.startsWith("pf:") == true }

    /** Prefab [p] used for a look (see [PrefabKind] for where it goes); the previous one tried goes. */
    fun tryPrefab(p: Prefab) {
        discardTry()
        val u = _ui.value
        val sel = u.selected
        val (nd, id) = Prefabs.instantiate(u.doc, p, sel?.id, placeholderImage(u.doc, sel))
        prefabTry = PrefabTry(p, u.doc, sel?.id)
        update { com.subspace.stickerlab.data.Migration.upgrade(nd) }
        select(id)
        _playing.value = true
        _trying.value = id.orEmpty() to "pf:${p.id}"
    }

    private fun keptPrefab(p: Prefab, on: Element?): String = when (p.kind) {
        PrefabKind.FX_BUNDLE -> "FX Bundle \"${p.name}\" added" + (on?.let { " to ${it.name}" } ?: " to the scene")
        PrefabKind.SCENE -> "Scene \"${p.name}\" set up (undo to go back)"
        PrefabKind.BACKDROP -> "Panel look \"${p.name}\" (tune it in the Effects tab)"
        PrefabKind.NODES -> "Node effect \"${p.name}\" added" + (on?.let { " to ${it.name}" } ?: " to the scene")
        else -> "\"${p.name}\" added"
    }

    /** A copy of the ready-made prefab [p] among the user's own. */
    fun copyPrefab(p: Prefab) {
        val taken = prefabRepo.prefabs.value.filter { it.kind == p.kind }.map { it.name }
        val name = generateSequence(1) { it + 1 }.map { if (it == 1) "${p.name} copy" else "${p.name} copy $it" }.first { it !in taken }
        prefabRepo.save(p.copy(id = Ids.new("pf"), name = name))
        showMessage("\"$name\" is one of yours now")
    }

    fun describePrefab(id: String, name: String, description: String, tags: List<String>) = prefabRepo.describe(id, name, description, tags)

    /** Keeps [p]; a picture of the one it replaces is let go. */
    private fun storePrefab(p: Prefab) { val id = prefabRepo.save(p).id; _thumbs.update { it - id } }

    fun releasePrefabThumbs() { thumbJob?.cancel(); _thumbs.value = emptyMap() }

    /** Saves the selected element with its content ([wholeScene] = the whole scene) as prefab [name]. */
    fun savePrefab(name: String, wholeScene: Boolean, backdrop: Boolean = false, description: String = "", tags: List<String> = emptyList()) {
        val d = _ui.value.doc
        if (!wholeScene && !backdrop && _ui.value.selected?.kind == ElementKind.CAMERA) { showMessage("The Camera can't be saved on its own"); return }
        val p = when {
            backdrop -> Prefabs.captureBackdrop(d, name, _ui.value.selectedId)
            wholeScene -> Prefabs.captureScene(d, name)
            else -> _ui.value.selected?.let { Prefabs.captureElement(d, it.id, name) }
        }
        if (p == null) { showMessage("Select an element first"); return }
        storePrefab(p.copy(description = description, tags = tags))
        showMessage("Saved to ${p.kind.label}")
    }

    /** Saves Node effect [modId] of element [elId] as node prefab [name] (Prefabs › Node effects). */
    fun saveNodePrefab(name: String, elId: String, modId: String) {
        val m = _ui.value.doc.element(elId)?.mods?.firstOrNull { it.id == modId && it.type == EffectType.NODE_FX } ?: return
        storePrefab(Prefabs.captureNodes(m, name))
        showMessage("Saved to ${PrefabKind.NODES.label}")
    }

    fun deletePrefab(p: Prefab) = prefabRepo.delete(p)

    /**
     * A new FX Bundle in the selected element (it applies to it; in a folder / empty: to its
     * content), or at the top level for the whole scene.
     */
    fun addBundle() {
        val sel = _ui.value.selected
        val b = Element(
            id = Ids.new("fb"), name = "FX Bundle", kind = ElementKind.FX_BUNDLE, parentId = sel?.id?.takeIf { it != AnimDoc.CAMERA_ID },
            bundle = BundleSettings(target = BundleTarget.PARENT),
        )
        edit { d -> com.subspace.stickerlab.data.NewElements.under(d, b, b.parentId, into = true) }
        select(b.id)
    }

    /**
     * Pack: moves effects [modIds] of element [elId] (null = all but its Bones) into an FX Bundle
     * right under it (its first one that applies to it, else a new one), in the same order.
     */
    fun packMods(elId: String, modIds: List<String>? = null) {
        val d0 = _ui.value.doc
        val el = d0.element(elId) ?: return
        if (el.kind == ElementKind.FX_BUNDLE || el.id == AnimDoc.CAMERA_ID) return
        val moving = el.mods.filter { it.type != EffectType.BEND && (modIds == null || it.id in modIds) }
        if (moving.isEmpty()) { showMessage("No effects to pack"); return }
        val ids = moving.map { it.id }.toSet()
        val existing = d0.elements.firstOrNull { it.parentId == el.id && it.kind == ElementKind.FX_BUNDLE && it.bundle.target == BundleTarget.PARENT }
        val bundleId = existing?.id ?: Ids.new("fb")
        edit { d ->
            val d1 = d.updateElement(el.id) { e -> e.copy(mods = e.mods.filter { it.id !in ids }) }
            if (existing != null) d1.updateElement(bundleId) { b -> b.copy(mods = b.mods + moving) }
            else d1.copy(
                elements = d1.elements + Element(
                    id = bundleId, name = com.subspace.stickerlab.data.NewElements.freeName("${el.name.ifBlank { el.kind.label }} FX", d1.elements.map { it.name }), kind = ElementKind.FX_BUNDLE, parentId = el.id,
                    bundle = BundleSettings(target = BundleTarget.PARENT), mods = moving,
                ),
            )
        }
        // links to the moved effects pointed at the element: they go
        edit { Links.prune(it) }
        showMessage(
            (if (moving.size == 1) "\"${moving[0].title}\" packed" else "${moving.size} effects packed") +
                " into ${existing?.name ?: "a new FX Bundle"}",
        )
    }

    /** The document as it is in the project's file; null = not known. */
    @Volatile private var savedDoc: AnimDoc? = null
    private val savedLock = Any()

    private var withinJob: Job? = null

    /** While the user edits without a pause ([scheduleSave] waits for one), saved every few seconds all the same. */
    private fun saveWithin() {
        if (withinJob?.isActive == true || savedDoc == null) return
        withinJob = viewModelScope.launch {
            delay(SAVE_WITHIN_MS)
            // (something only tried in a menu is not in the project yet)
            if (_trying.value == null) withContext(Dispatchers.IO) { saveNow() }
        }
    }

    /** The app goes to the background, where the system may end it any time: saved at once. */
    fun saveAway() {
        if (savedDoc == null || _trying.value != null) return
        val steps = history.toList(); val pos = historyPos
        viewModelScope.launch(Dispatchers.IO) { saveNow(); dir?.let { EditHistory.save(it, steps, pos) } }
    }

    /** Pictures [doc] shows that were taken out of the project (undo, an earlier version) are there again. */
    private fun bringImages(doc: AnimDoc) {
        val d = dir ?: return
        val gone = usedImages(doc).filter { it.isNotEmpty() && it !in images }
        if (gone.isEmpty()) return
        viewModelScope.launch {
            val got = withContext(Dispatchers.IO) { gone.mapNotNull { n -> runCatching { n to LabStore.loadImage(d, n) }.getOrNull() }.toMap() }
            if (got.isEmpty()) return@launch
            withContext(renderThread) { setImages(images + got) }
            updateSourceImage()
        }
    }

    /** What was deleted from the project lately, the last first ([putBack]). */
    val deleted = MutableStateFlow<List<com.subspace.stickerlab.data.Deleted>>(emptyList())
    @Volatile private var savedDeleted: List<com.subspace.stickerlab.data.Deleted> = emptyList()

    /** Puts the elements of [x] back into the scene. */
    fun putBack(x: com.subspace.stickerlab.data.Deleted) {
        edit { EditHistory.putBack(it, x) }
        deleted.value = deleted.value.filter { it !== x }
        bringImages(_ui.value.doc)
        select(x.elements.first().id)
        scheduleSave()
    }

    /** The project's folder once it is open, for its list of saves. */
    val projectDir: java.io.File? get() = dir?.takeIf { _ui.value.loaded }

    /** A copy of the project as it is now, called [title]; the editor stays in this one. */
    fun launchDuplicate(title: String) { viewModelScope.launch { duplicateProject(title) } }

    suspend fun duplicateProject(title: String) {
        val d = dir ?: return
        val made = withContext(Dispatchers.IO) {
            runCatching {
                saveNow()
                LabStore.dir(getApplication(), LabStore.duplicate(getApplication(), d.name, title)).also { savePreviews(it, _ui.value.doc) }
            }
        }
        made.onSuccess { LabStore.listChanged.value++; showMessage("Saved as \"$title\". You are still in \"${_ui.value.title.ifBlank { "this project" }}\".") }
            .onFailure { e -> showMessage("Could not duplicate: ${e.message}") }
    }

    /** The project as it is now is kept as a save of the user's own. */
    suspend fun keepSave() = withContext(Dispatchers.IO) { dir?.let { saveNow(); LabStore.keepNow(it) } }

    /** The project is as in save [v] again: one step that undo takes back; how it was until now is a save too. */
    suspend fun goBackTo(v: java.io.File) {
        val d = dir ?: return
        val doc = withContext(Dispatchers.IO) { LabStore.readVersion(v).also { saveNow(); LabStore.keepCurrent(d) } }
        _ui.update { it.copy(doc = doc) }
        commit()
        bringImages(doc); updateSourceImage()
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(600)
            withContext(Dispatchers.IO) { saveNow() }
        }
    }

    /**
     * Writes the document; [closing] = the editor closes: also the home screen's thumbnail and
     * animated preview (not at every save while editing: they would take CPU from the preview).
     */
    private fun saveNow(closing: Boolean = false): Unit = synchronized(savedLock) {
        val d = dir ?: return
        val doc = _ui.value.doc
        val gone = deleted.value
        if (gone !== savedDeleted) runCatching { EditHistory.saveDeleted(d, gone) }.onSuccess { savedDeleted = gone }
        // (nothing changed since: the file is left alone)
        if (doc !== savedDoc && doc != savedDoc) {
            runCatching { LabStore.saveDoc(d, doc) }.onSuccess { savedDoc = doc }
                .onFailure { e -> showMessage("Could not save: ${e.message}") }
        }
        // (opened and closed again without a change: its previews are still right)
        if (!closing || !com.subspace.stickerlab.anim.PreviewGifs.stale(d) && java.io.File(d, LabStore.THUMB).exists()) return
        savePreviews(d, doc)
    }

    /** The home screen's pictures of [doc] in folder [d]. */
    private fun savePreviews(d: File, doc: AnimDoc) {
        // in the background, once the editor is closed (the still picture is one of its frames)
        com.subspace.stickerlab.anim.PreviewGifs.schedule(d, doc, previews, wait = 0L)
    }

    /** A frame that shows the effect (frame 0 is often the plain rest position). */
    private fun frameForThumb(doc: AnimDoc) = doc.output.frames / 4

    /** The document [el]'s hierarchy preview is drawn from, or null when it draws nothing. */
    private fun layerPreviewDoc(doc: AnimDoc, el: Element): AnimDoc? {
        val base = el.copy(parentId = null, parentBone = null, linkedTo = null, visible = true)
        val elements = when {
            el.kind.pictured -> listOf(
                base.copy(
                    motion = MotionSettings(),
                    transform = el.transform.copy(x = 0.5f, y = 0.5f, size = 0.8f, scale = 1f, rotation = 0f, opacity = 1f),
                ),
            )
            el.kind.draws -> listOf(base)
            el.kind == ElementKind.FAKE_MOTION || el.kind == ElementKind.FAKE_TIME || el.kind == ElementKind.CAMERA || el.kind.acts -> return null
            // containers: with everything inside them, where it sits in the frame
            else -> {
                val inside = doc.elements.filter { it.id != el.id && doc.isInside(it.id, el.id) }
                if (inside.none { it.kind.draws }) return null
                doc.drawOrder().filter { it.id == el.id || it in inside }.map { if (it.id == el.id) base else it }
            }
        }
        return AnimDoc(version = 2, output = doc.output, elements = elements)
    }

    /** Redraws the hierarchy previews whose element changed (in the background, after edits settle). */
    private fun requestLayerPreviews(doc: AnimDoc) {
        val prev = layerPreviewJob
        layerPreviewJob = viewModelScope.launch(Dispatchers.Default) {
            // one at a time: an older pass never writes over a newer one
            prev?.cancelAndJoin()
            delay(250)
            val version = imagesVersion
            val wanted = doc.elements.mapNotNull { el -> layerPreviewDoc(doc, el)?.let { el.id to it } }
            val have = _layerPreviews.value.filterKeys { id -> wanted.any { it.first == id } }.toMutableMap()
            if (have.size != _layerPreviews.value.size) _layerPreviews.value = have.toMap()
            val todo = wanted.filter { (id, d) -> layerPreviewKeys[id] != d.hashCode() * 31 + version || id !in have }
            if (todo.isEmpty()) return@launch
            val r = FrameRenderer(LAYER_PREVIEW, allowGpu = false)
            val src = ImageCache({ previews }) { el -> ceil(LAYER_PREVIEW * el.transform.size * 1.3f).toInt() }
            for ((id, d) in todo) {
                here()
                kotlinx.coroutines.yield()
                val bmp = runCatching { r.render(src, d, frameForThumb(d), d.output.frames) }.getOrNull() ?: continue
                have[id] = bmp.asImageBitmap()
                layerPreviewKeys[id] = d.hashCode() * 31 + version
                _layerPreviews.value = have.toMap()
            }
        }
    }

    // ---- hierarchy ------------------------------------------------------------------------

    fun select(id: String?) {
        _ui.update { u ->
            // the transform tool stays on and moves to the newly selected element (off when that one has no place)
            val pl = u.placing
            val placing = if (pl != null && pl.kind.isElement && pl.id != id) {
                u.doc.element(id)?.takeIf { !it.kind.folderLike && it.kind != ElementKind.BACKGROUND && it.kind != ElementKind.CAMERA }
                    ?.let { e -> pl.copy(id = e.id, label = e.name.ifBlank { e.kind.label }) }
            } else pl
            // (while several are selected, another one joins them; the camera is only ever alone)
            u.copy(selectedId = id, placing = placing, picked = if (id == AnimDoc.CAMERA_ID) null else u.picked?.let { if (id == null) it else it + id }, fxOnly = u.fxOnly.takeIf { id != AnimDoc.CAMERA_ID })
        }
        turnStart = null
        updateSourceImage()
    }

    // ---- several elements ------------------------------------------------------------------

    /** Starts selecting several (with the selected one), or goes back to one. */
    fun pickSeveral(on: Boolean) = _ui.update { u -> u.copy(picked = if (on) setOfNotNull(u.selected?.id?.takeIf { it != AnimDoc.CAMERA_ID }) else null, fxOnly = null) }

    /** A tap on [id] in a hierarchy: selected; while several are being selected, it joins them or leaves. */
    fun tapElement(id: String) {
        val picked = _ui.value.picked
        if (picked == null || id !in picked) return select(id)
        val left = picked - id
        if (_ui.value.selectedId == id) left.lastOrNull()?.let { select(it) }
        _ui.update { it.copy(picked = left) }
    }

    /** All elements, or none. */
    fun pickAllElements(on: Boolean) = _ui.update { u -> u.copy(picked = if (on) u.doc.elements.map { it.id }.toSet() else emptySet()) }

    /** Lists only the effects of [kind] of the elements selected together (null: all that they share). */
    fun setFxOnly(kind: String?) = _ui.update { it.copy(fxOnly = kind) }

    /** [f] done to each of the elements selected together. */
    fun editPicked(f: (Element) -> Element) {
        val ids = _ui.value.picked ?: return
        edit { d -> ids.fold(d) { a, id -> a.updateElement(id, f) } }
    }

    /** Copies of the picked elements (with what is in them); the copies are picked then. */
    fun duplicatePicked() {
        val d = _ui.value.doc; val ids = _ui.value.picked ?: return
        val copies = LinkedHashSet<String>()
        asOne { d.elements.filter { e -> e.id in ids && ids.none { it != e.id && d.isInside(e.id, it) } }.forEach { e -> duplicateElement(e.id); _ui.value.selectedId?.let { copies += it } } }
        _ui.update { it.copy(picked = copies) }
    }

    fun deletePicked() {
        val ids = _ui.value.picked ?: return
        asOne { ids.forEach { deleteElement(it) } }
        pickSeveral(false)
    }

    /** Elements [ids] with what is in them onto the clipboard, to paste here or in another project. */
    fun copyElements(ids: Set<String>) {
        val e = com.subspace.stickerlab.data.ElementClips.copy(_ui.value.doc, ids, projectId) ?: return showMessage("Nothing to copy")
        clipboard.put(e)
        showMessage("Copied: ${e.label}")
    }

    /** The same, and they go from here. */
    fun cutElements(ids: Set<String>) {
        copyElements(ids)
        val roots = com.subspace.stickerlab.data.ElementClips.roots(_ui.value.doc, ids)
        asOne { roots.forEach { deleteElement(it.id, withContent = true) } }
        pickSeveral(false)
    }

    /** The elements copied in [e] pasted right in front of the selected one, or [into] it; they are selected then. */
    fun pasteElements(e: ClipEntry, into: Boolean = false) {
        val from = LabStore.dir(ctx, e.projectId); val to = dir ?: return
        val names = e.elements.filter { it.isImage && it.image.isNotEmpty() }.map { it.image }.toSet()
        if (e.projectId == projectId || names.isEmpty()) { putPasted(e, into); if (names.isNotEmpty()) bringImages(_ui.value.doc); return }
        if (_ui.value.importing) return
        // the pictures of another project come along (there they may have the names of others here)
        _ui.update { it.copy(importing = true) }
        viewModelScope.launch {
            val got = withContext(Dispatchers.IO) {
                names.mapNotNull { n -> runCatching { LabStore.copyImage(from, n, to)?.let { m -> Triple(n, m, LabStore.loadImage(to, m)) } }.getOrNull() }
            }
            if (got.isNotEmpty()) withContext(renderThread) { setImages(images + got.associate { it.second to it.third }) }
            _ui.update { it.copy(importing = false) }
            val now = got.associate { it.first to it.second }
            putPasted(e.copy(elements = e.elements.map { x -> if (x.image !in names || !x.isImage) x else now[x.image]?.let { x.copy(image = it) } ?: x.copy(image = "", placeholder = true) }), into)
            if (now.size < names.size) showMessage("Pasted ${e.label}, but ${names.size - now.size} of its pictures are gone")
        }
    }

    private fun putPasted(e: ClipEntry, into: Boolean) {
        val sel = _ui.value.selected?.id?.takeIf { it != AnimDoc.CAMERA_ID }
        val (doc, ids) = com.subspace.stickerlab.data.ElementClips.paste(_ui.value.doc, e, sel, into)
        if (ids.isEmpty()) return
        edit { com.subspace.stickerlab.data.Migration.upgrade(doc) }
        _ui.update { it.copy(picked = null) }
        select(ids.last())
        if (ids.size > 1) _ui.update { it.copy(picked = ids) }
        updateSourceImage()
        showMessage("Pasted ${e.label}")
    }

    /** Elements [ids] into a new folder where the frontmost of them is; they stay where they are on screen. */
    fun folderOf(ids: Set<String>) {
        val roots = com.subspace.stickerlab.data.ElementClips.roots(_ui.value.doc, ids).ifEmpty { return }
        val top = roots.last()
        val fo = Element(id = Ids.new("fo"), name = "Folder", kind = ElementKind.FOLDER, parentId = top.parentId, parentBone = top.parentBone).withZ(top.z)
        asOne {
            edit { d -> d.copy(elements = d.elements.flatMap { if (it.id == top.id) listOf(it) + com.subspace.stickerlab.data.NewElements.named(d, listOf(fo)) else listOf(it) }) }
            roots.forEach { setParent(it.id, fo.id) }
        }
        pickSeveral(false); select(fo.id)
    }

    /** The effects or the motion copied in [e] onto each of [ids], as one step: effects are added, the motion takes the place of theirs. */
    fun pasteOnto(e: ClipEntry, ids: Set<String>) {
        asOne { ids.forEach { if (e.kind == ClipKind.EFFECT) pasteEffectsAsNew(e, it) else paste(e, Props.motionAll(it)) } }
        showMessage("Pasted ${e.label}" + if (ids.size > 1) " onto ${ids.size} elements" else "")
    }

    fun showElements(ids: Set<String>, on: Boolean) = edit { d -> ids.fold(d) { a, id -> a.updateElement(id) { it.copy(visible = on) } } }

    fun deleteElements(ids: Set<String>, withContent: Boolean) {
        asOne { ids.forEach { deleteElement(it, withContent) } }
        pickSeveral(false)
    }

    /** Folds or unfolds every element that has something in it. */
    fun foldAll(on: Boolean) = edit { d -> d.copy(elements = d.elements.map { e -> if (e.collapsed != on && d.siblings(e.id).isNotEmpty()) e.copy(collapsed = on) else e }) }

    /** The effects [refs] deleted, each from its element. */
    fun deleteEffects(refs: List<com.subspace.stickerlab.data.EffectRef>) = edit { d ->
        Links.prune(refs.fold(d) { a, r -> a.updateElement(r.element) { e -> e.copy(mods = e.mods.filter { it.id != r.effect }) } })
    }

    /** What the elements selected together are moved by: along x and y (shares of the frame), turned (degrees) and scaled. */
    data class GroupMove(val x: Float = 0f, val y: Float = 0f, val turn: Float = 0f, val scale: Float = 1f)

    /** Where they were when the slider was taken: each one with its place in the frame and the way back into its parent's space. */
    private class GroupStart(val parts: List<Part>, val midX: Float, val midY: Float, val size: Float) {
        class Part(val el: Element, val x: Float, val y: Float, val into: Matrix?, val off: Float)
    }
    private var groupStart: GroupStart? = null

    /** Moves the elements selected together by [by] from where they were when this began (until [groupMoved]); [own]: each turned and scaled about itself, else about the middle of all. */
    fun moveGroup(by: GroupMove, own: Boolean) {
        val start = groupStart ?: run {
            val d = _ui.value.doc; val ev = currentEval(d); val size = previewSize(d).toFloat()
            val parts = com.subspace.stickerlab.data.SharedEffects.movable(d, _ui.value.picked.orEmpty()).mapNotNull { e ->
                val rest = ev.state(e.id)?.rest ?: return@mapNotNull null
                val at = MatrixMath.map(rest, if (e.pivot.on) e.pivot.x * size else 0f, if (e.pivot.on) e.pivot.y * size else 0f)
                val space = d.spaceParent(e); val t = e.transform
                GroupStart.Part(e, at.x, at.y, space?.let { MatrixMath.inverse(ev.childSpace(it.id, t.followMove, t.followScale, t.followRotate, e)) }, if (space != null) 0.5f else 0f)
            }
            if (parts.isEmpty()) return
            GroupStart(parts, (parts.minOf { it.x } + parts.maxOf { it.x }) / 2f, (parts.minOf { it.y } + parts.maxOf { it.y }) / 2f, size).also { groupStart = it }
        }
        val a = Math.toRadians(by.turn.toDouble()); val cos = kotlin.math.cos(a).toFloat() * by.scale; val sin = kotlin.math.sin(a).toFloat() * by.scale
        update { doc -> start.parts.fold(doc) { d, p ->
            val dx = p.x - start.midX; val dy = p.y - start.midY
            var x = (if (own) p.x else start.midX + dx * cos - dy * sin) + by.x * start.size; var y = (if (own) p.y else start.midY + dx * sin + dy * cos) + by.y * start.size
            p.into?.let { m -> MatrixMath.map(m, x, y).let { x = it.x; y = it.y } }
            val t = p.el.transform; val px = if (p.el.pivot.on) p.el.pivot.x else 0f; val py = if (p.el.pivot.on) p.el.pivot.y else 0f
            val stays = by.x == 0f && by.y == 0f && (own || by.turn == 0f && by.scale == 1f)
            d.updateElement(p.el.id) { e -> e.copy(transform = t.copy(
                x = if (stays) t.x else x / start.size - px + p.off, y = if (stays) t.y else y / start.size - py + p.off,
                rotation = t.rotation + by.turn, scale = (t.scale * by.scale).coerceAtLeast(0.01f),
            )) }
        } }
    }

    /** The slider was let go: one undo step. */
    fun groupMoved() { groupStart = null; commit() }

    /** Adds another image from [uri] (gallery / files) as a new element under the selected one. */
    fun addImage(uri: Uri) = importImage(uri) { im ->
        val n = _ui.value.doc.elements.count { it.isImage } + 1
        val el = Element(
            id = Ids.new("st"), name = im.title.ifBlank { "Image" }, kind = ElementKind.IMAGE, image = im.name,
            transform = Transform(size = 0.45f, x = 0.5f + 0.08f * (n % 3 - 1), y = 0.5f),
            sheet = sheetOf(im) ?: com.subspace.stickerlab.data.SpriteSheet(),
        )
        insertElement(el)
        im.sheet?.let { showMessage("GIF added as a spritesheet: ${it.count} frames") }
    }

    /** Spritesheets of pictures imported from GIFs this session: picking one of them for an image turns its sheet on. */
    private val importedSheets = HashMap<String, com.subspace.stickerlab.data.SpriteSheet>()

    /** The sheet of an imported GIF, timed to play whole times per loop near its own speed (null = a still picture). */
    private fun sheetOf(im: LabStore.Imported): com.subspace.stickerlab.data.SpriteSheet? =
        im.sheet?.copy(plays = LabStore.sheetPlays(im.seconds, _ui.value.doc.output.seconds))?.also { importedSheets[im.name] = it }

    /**
     * Image [elId] shows picture [name]: a picture imported from a GIF brings its sheet along;
     * another picture turns the sheet off (its grid stays for turning it on again).
     */
    fun setElementImage(elId: String, name: String) = edit { d ->
        d.updateElement(elId) { e ->
            val sh = importedSheets[name]
            e.copy(image = name, placeholder = false, sheet = sh ?: if (name == e.image) e.sheet else e.sheet.copy(on = false))
        }
    }

    /**
     * Imports a spritesheet for image [elId]: a GIF (packed into a grid) or a picture kept whole,
     * whose grid is the image's sheet settings (turned on).
     */
    fun importSheet(uri: Uri, elId: String) = importImage(uri, whole = true) { im ->
        val sh = sheetOf(im)
        edit { d ->
            d.updateElement(elId) { e ->
                e.copy(image = im.name, placeholder = false, sheet = sh ?: e.sheet.copy(on = true))
            }
        }
        showMessage(if (sh != null) "GIF imported: ${sh.count} frames (${sh.cols} × ${sh.rows})" else "Spritesheet imported: set its columns and rows")
    }

    /** Adds picture [name] (already in the project) as a new image. */
    fun addImageFromMedia(name: String) {
        val n = _ui.value.doc.elements.count { it.isImage } + 1
        insertElement(
            Element(
                id = Ids.new("st"), name = "Image", kind = ElementKind.IMAGE, image = name,
                transform = Transform(size = 0.45f, x = 0.5f + 0.08f * (n % 3 - 1), y = 0.5f),
            ),
        )
    }

    /** Imports a picture into the project's media only (Library › Media); [then] = e.g. use it for a global value. */
    fun importMedia(uri: Uri, then: ((String) -> Unit)? = null) = importImage(uri) { im ->
        sheetOf(im)
        if (then != null) then(im.name) else showMessage(if (im.sheet != null) "GIF added to Media as a spritesheet" else "Picture added to Media")
    }

    /** Copies the picture at [uri] into the project and loads it, then calls [done] with it ([whole]: no margins trimmed). */
    private fun importImage(uri: Uri, whole: Boolean = false, done: (LabStore.Imported) -> Unit) {
        val d = dir ?: return
        if (_ui.value.importing) return
        _ui.update { it.copy(importing = true) }
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val im = LabStore.addImage(ctx, d, uri, whole)
                    im to LabStore.loadImage(d, im.name)
                }
            }
            r.onSuccess { (im, bmp) ->
                withContext(renderThread) { setImages(images + (im.name to bmp)) }
                _ui.update { it.copy(importing = false) }
                done(im)
            }.onFailure { e -> _ui.update { it.copy(importing = false, message = "Could not load the picture: ${e.message}") } }
        }
    }

    /** Pixel size of a picture of the project (null = not loaded). */
    fun imageSize(name: String): Pair<Int, Int>? = images[name]?.let { it.width to it.height }

    /**
     * Deletes pictures from the project. Pictures an image still shows are kept (Library › Media
     * only offers unused ones).
     */
    fun removeMedia(names: Collection<String>) {
        val d = dir ?: return
        val used = usedImages(_ui.value.doc)
        val drop = names.filter { it !in used }.toSet()
        if (drop.isEmpty()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { drop.forEach { runCatching { LabStore.removeImage(d, it) } } }
            withContext(renderThread) { setImages(images - drop) }
            showMessage(if (drop.size == 1) "Picture removed" else "${drop.size} pictures removed")
        }
    }

    // ---- global values ---------------------------------------------------------------------

    /** Marks the value at [path] as a global value, or unmarks it. */
    fun toggleGlobal(path: String) = edit { d ->
        if (d.globals.any { it.path == path }) d.copy(globals = d.globals.filterNot { it.path == path })
        else d.copy(globals = d.globals + com.subspace.stickerlab.data.GlobalField(path = path))
    }

    /** Value [key] of Node effect [modId] of [elId] shows in the Effects tab too, or no more ([com.subspace.stickerlab.data.NodeGraph.exposed]). */
    fun toggleNodeExposed(elId: String, modId: String, key: String) = edit { d ->
        d.updateElement(elId) { e ->
            e.updateMod(modId) { m ->
                val g = m.graph ?: com.subspace.stickerlab.data.NodeDefaults.graph
                m.copy(graph = g.withExposed(key, key !in g.exposed))
            }
        }
    }

    fun renameGlobal(id: String, label: String) = update { d -> d.copy(globals = d.globals.map { if (it.id == id) it.copy(label = label) else it }) }

    /** The Inputs tab slider of number field [id] runs over [min]..[max] (null = the value's usual range). */
    fun setGlobalRange(id: String, min: Float?, max: Float?, live: Boolean = false) {
        val g: (AnimDoc) -> AnimDoc = { d -> d.copy(globals = d.globals.map { if (it.id == id) it.copy(min = min, max = max) else it }) }
        if (live) update(g) else edit(g)
    }

    /** The slider of the value at [path] slides freely, or no more (following a variable: the variable's). */
    fun toggleFreeSlide(path: String) = edit { d ->
        val v = com.subspace.stickerlab.data.Variables.boundTo(d, path)
        when {
            v != null -> d.copy(variables = d.variables.map { if (it.id == v.id) it.copy(free = !it.free) else it }, freeSlides = d.freeSlides - path)
            path in d.freeSlides -> d.copy(freeSlides = d.freeSlides - path)
            else -> d.copy(freeSlides = d.freeSlides + path)
        }
    }

    // ---- slider ranges ----------------------------------------------------------------------

    /** The slider of the value at [path] runs over [min]..[max] wherever it is shown; null = its usual range again. */
    fun setFieldRange(path: String, min: Float?, max: Float?, live: Boolean = false) {
        val g: (AnimDoc) -> AnimDoc = { d ->
            val rest = d.ranges.filter { it.path != path }
            d.copy(ranges = if (min == null || max == null) rest else rest + com.subspace.stickerlab.data.FieldRange(path, min, max, curve = true))
        }
        if (live) update(g) else edit(g)
    }

    /** The slider of the value at [path] goes in steps of [step] (its value now too, within [lo]..[hi]); null = no more. */
    fun setFieldStep(path: String, step: Float?, lo: Float, hi: Float) = edit { d ->
        val rest = d.copy(steps = d.steps.filter { it.path != path })
        if (step == null) return@edit rest
        val now = com.subspace.stickerlab.data.Props.number(d, path)
        val int = com.subspace.stickerlab.data.Props.spec(d, path)?.kind == com.subspace.stickerlab.data.ParamKind.INT || path in d.wholes
        rest.copy(steps = rest.steps + com.subspace.stickerlab.data.FieldStep(path, step))
            .let { x -> if (now == null) x else com.subspace.stickerlab.data.Props.setNumber(x, path, com.subspace.stickerlab.data.Steps.fit(now, step, int, lo, hi)) }
    }

    // ---- global input variables -----------------------------------------------------------

    /** A new variable of [type] (named "<type> n" unless [name] is given); returns its id. */
    fun addVariable(type: com.subspace.stickerlab.data.VarType, name: String? = null): String {
        val d0 = _ui.value.doc
        val v = com.subspace.stickerlab.data.GlobalVariable(
            name = name?.takeIf { it.isNotBlank() } ?: com.subspace.stickerlab.data.Variables.freeName(d0, type),
            type = type,
            text = if (type == com.subspace.stickerlab.data.VarType.TEXT) "Text" else "",
            value = if (type == com.subspace.stickerlab.data.VarType.INT) 1f else 0.5f,
            max = if (type == com.subspace.stickerlab.data.VarType.INT) 10f else 1f,
        )
        edit { d -> d.copy(variables = d.variables + v) }
        return v.id
    }

    /** The range [v] goes back to: the one of the first value that follows it, else a new one's. */
    fun usualRange(v: com.subspace.stickerlab.data.GlobalVariable): Pair<Float, Float> {
        val d = _ui.value.doc
        val spec = d.globals.firstNotNullOfOrNull { g -> if (g.variable == v.id) Props.spec(d, g.path) else null }
        return if (spec != null) spec.min to spec.max else 0f to if (v.type == com.subspace.stickerlab.data.VarType.INT) 10f else 1f
    }

    fun updateVariable(id: String, live: Boolean = false, f: (com.subspace.stickerlab.data.GlobalVariable) -> com.subspace.stickerlab.data.GlobalVariable) {
        val g: (AnimDoc) -> AnimDoc = { d -> d.copy(variables = d.variables.map { if (it.id == id) f(it) else it }) }
        if (live) update(g) else edit(g)
    }

    fun deleteVariable(id: String) = edit { d -> com.subspace.stickerlab.data.Variables.remove(d, id) }

    fun moveVariable(id: String, delta: Int) = edit { d ->
        val i = d.variables.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j !in d.variables.indices) d
        else d.copy(variables = d.variables.toMutableList().apply { add(j, removeAt(i)) })
    }

    /** The value at [path] becomes a global value that follows variable [varId] (null = its own value again). */
    fun bindGlobal(path: String, varId: String?) = edit { d ->
        val has = d.globals.any { it.path == path }
        val globals = if (has) d.globals.map { if (it.path == path) it.copy(variable = varId) else it }
        else d.globals + com.subspace.stickerlab.data.GlobalField(path = path, variable = varId)
        d.copy(globals = globals)
    }

    /** A new variable named [name] holding the value at [path] now (and its range), bound to it. */
    fun bindNewVariable(path: String, name: String) {
        val d0 = _ui.value.doc
        val type = com.subspace.stickerlab.data.Variables.typeFor(d0, path) ?: return
        val spec = Props.spec(d0, path)
        val v = com.subspace.stickerlab.data.GlobalVariable(
            name = name.ifBlank { com.subspace.stickerlab.data.Variables.freeName(d0, type) },
            type = type,
            text = Props.text(d0, path).orEmpty(),
            value = Props.number(d0, path) ?: 0f,
            min = spec?.min ?: 0f,
            max = spec?.max ?: 1f,
        )
        edit { d ->
            val has = d.globals.any { it.path == path }
            d.copy(
                variables = d.variables + v,
                globals = if (has) d.globals.map { if (it.path == path) it.copy(variable = v.id) else it }
                else d.globals + com.subspace.stickerlab.data.GlobalField(path = path, variable = v.id),
            )
        }
    }

    /** The value curve of [path] uses global curve [varId] (null = its own curve, a copy of the global one). */
    fun setDriverVariable(path: String, varId: String?) = edit { d ->
        d.copy(
            drivers = d.drivers.map { dr ->
                if (!dr.isOf(path, false)) dr
                else if (varId == null) dr.resolved(d).copy(variable = null)
                else dr.copy(variable = varId)
            },
        )
    }

    /** Gradient effect [modId] of [elId] uses gradient variable [varId] (null = its own stops, kept as they are). */
    fun setEffectGradientVar(elId: String, modId: String, varId: String?) = edit { d ->
        d.updateElement(elId) { e -> e.updateMod(modId) { it.copy(gradientVar = varId) } }
    }

    /** A new gradient variable named [name] from the stops of Gradient effect [modId] of [elId] (which then uses it). */
    fun modGradientToVariable(elId: String, modId: String, name: String) {
        val d0 = _ui.value.doc
        val m = d0.element(elId)?.mod(modId) ?: return
        val type = com.subspace.stickerlab.data.VarType.GRADIENT
        val v = com.subspace.stickerlab.data.GlobalVariable(
            name = name.ifBlank { com.subspace.stickerlab.data.Variables.freeName(d0, type) }, type = type,
            stops = com.subspace.stickerlab.data.GlobalVariable.stopsOf(com.subspace.stickerlab.data.Gradients.stops(m)),
        )
        edit { d -> d.copy(variables = d.variables + v).updateElement(elId) { e -> e.updateMod(modId) { it.copy(gradientVar = v.id) } } }
    }

    /** Particle system [elId] colors from gradient variable [varId] (gradient color modes); a new one when [varId] is null and [create]. */
    fun setParticleGradient(elId: String, varId: String?, create: Boolean = false) {
        val id = if (varId == null && create) addVariable(com.subspace.stickerlab.data.VarType.GRADIENT) else varId
        edit { d -> d.updateElement(elId) { it.copy(particleGradient = id.orEmpty()) } }
    }

    /** The same for the own gradient of its trails. */
    fun setTrailGradient(elId: String, varId: String?, create: Boolean = false) {
        val id = if (varId == null && create) addVariable(com.subspace.stickerlab.data.VarType.GRADIENT) else varId
        edit { d -> d.updateElement(elId) { it.copy(trailGradient = id.orEmpty()) } }
    }

    /** A new global curve named [name] from the value curve of [path] (which then uses it). */
    fun driverToVariable(path: String, name: String) {
        val d0 = _ui.value.doc
        val dr = com.subspace.stickerlab.data.Drivers.curve(d0, path) ?: return
        val type = com.subspace.stickerlab.data.VarType.CURVE
        val v = com.subspace.stickerlab.data.GlobalVariable(
            name = name.ifBlank { com.subspace.stickerlab.data.Variables.freeName(d0, type) }, type = type,
            points = dr.points, shape = dr.shape, repeats = dr.repeats,
        )
        edit { d -> d.copy(variables = d.variables + v, drivers = d.drivers.map { if (it.isOf(path, false)) it.copy(variable = v.id) else it }) }
    }

    fun moveGlobal(id: String, delta: Int) = edit { d ->
        val i = d.globals.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j !in d.globals.indices) d
        else d.copy(globals = d.globals.toMutableList().apply { add(j, removeAt(i)) })
    }

    /** Image [elId] shows the same picture as image [sourceId] (a live link); null = its own picture again. */
    fun linkImage(elId: String, sourceId: String?) = edit { d ->
        val target = Props.image(elId)
        val rest = d.links.filterNot { it.kind == com.subspace.stickerlab.data.LinkKind.IMAGE && it.target == target }
        d.copy(
            links = if (sourceId == null || sourceId == elId) rest
            else rest + com.subspace.stickerlab.data.PropLink(kind = com.subspace.stickerlab.data.LinkKind.IMAGE, source = Props.image(sourceId), target = target),
        )
    }

    /** A new element right underneath the selected one in the hierarchy ([com.subspace.stickerlab.data.NewElements]), selected. */
    private fun insertElement(el: Element) {
        val sel = _ui.value.selected?.id
        edit { d -> com.subspace.stickerlab.data.NewElements.under(d, el, sel) }
        select(el.id)
    }

    /** Empty placeholder: position / rotation / scale / motion for its children, no picture. */
    fun addGroup() = insertElement(Element(id = Ids.new("gr"), name = "Empty", kind = ElementKind.GROUP))

    /** A Fake motion container ([ElementKind.FAKE_MOTION]): its motion is felt by its content, which stays in place. */
    fun addFakeMotion() = insertElement(Element(id = Ids.new("fm"), name = "Fake motion", kind = ElementKind.FAKE_MOTION))

    /** A force field of [kind] standing in the hierarchy ([ElementKind.FORCE_FIELD]): it moves the particles and the bones of the whole scene. */
    fun addFieldElement(kind: Int) {
        val wind = kind == com.subspace.stickerlab.data.ForceFields.WIND
        insertElement(Element(
            id = Ids.new("fo"), name = com.subspace.stickerlab.data.ForceFields.KINDS.getOrElse(kind) { "Force field" }, kind = ElementKind.FORCE_FIELD,
            affects = com.subspace.stickerlab.data.Affects.BOTH,
            forceFields = listOf(com.subspace.stickerlab.data.ForceField(
                kind = kind, strength = if (kind == com.subspace.stickerlab.data.ForceFields.TURBULENCE) 0.3f else 0.5f,
                // wind blows evenly over the whole frame, the others around their place
                radius = if (wind) 1.5f else 0.6f, falloff = if (wind) 2 else 1,
            )),
        ))
    }

    /** A Collider ([ElementKind.COLLIDER]) of [shape]: particles bounce off it, bones bend around it. */
    fun addCollider(shape: Int, hollow: Boolean = false) {
        val ground = shape == com.subspace.stickerlab.data.ColliderSettings.GROUND
        insertElement(Element(
            id = Ids.new("co"), name = if (hollow) "Container" else com.subspace.stickerlab.data.ColliderSettings.SHAPES.getOrElse(shape) { "Collider" }, kind = ElementKind.COLLIDER,
            affects = com.subspace.stickerlab.data.Affects.BOTH,
            collider = com.subspace.stickerlab.data.ColliderSettings(shape = shape, hollow = hollow, width = if (hollow) 0.8f else 0.3f, height = if (hollow) 0.8f else 0.2f),
            transform = com.subspace.stickerlab.data.Transform(x = 0.5f, y = if (ground) 0.85f else 0.5f),
        ))
    }

    /** A Fake time container ([ElementKind.FAKE_TIME]): its content (or, [global], the whole scene) runs on its time curve. */
    fun addFakeTime(global: Boolean = false) = insertElement(
        Element(
            id = Ids.new("ft"), name = if (global) "Global time" else "Fake time", kind = ElementKind.FAKE_TIME,
            fakeTime = com.subspace.stickerlab.data.FakeTimeSettings(global = global),
        ),
    )

    // ---- markers (named moments of the loop) ------------------------------------------------

    /** A new marker at loop time [time] (default: the frame shown), named [name] or "Marker n"; returns its id. */
    fun addMarker(time: Float? = null, name: String? = null): String {
        val d = _ui.value.doc
        val t = time ?: (_index.value / d.output.frames.coerceAtLeast(1).toFloat())
        val colors = com.subspace.stickerlab.data.TimeMarker.KEY_COLORS
        var n = d.markers.size + 1
        while (d.markers.any { it.name == "Marker $n" }) n++
        val k = com.subspace.stickerlab.data.TimeMarker(
            name = name?.takeIf { it.isNotBlank() } ?: "Marker $n", time = t.coerceIn(0f, 0.9999f), color = colors[d.markers.size % colors.size],
        )
        edit { it.copy(markers = it.markers + k) }
        return k.id
    }

    /** Changes marker [id] ([live] = while dragging, no undo step yet). */
    fun updateMarker(id: String, live: Boolean = false, f: (com.subspace.stickerlab.data.TimeMarker) -> com.subspace.stickerlab.data.TimeMarker) {
        val g: (AnimDoc) -> AnimDoc = { d -> d.copy(markers = d.markers.map { if (it.id == id) f(it) else it }) }
        if (live) update(g) else edit(g)
    }

    fun deleteMarker(id: String) = edit { d -> d.copy(markers = d.markers.filter { it.id != id }) }

    /** Goes to the frame of marker [id]. */
    fun seekMarker(id: String) {
        val d = _ui.value.doc
        val k = d.markers.firstOrNull { it.id == id } ?: return
        val frames = d.output.frames.coerceAtLeast(1)
        seek(Math.round(k.time * frames - 0.5f).coerceIn(0, frames - 1))
    }

    /** A Text element ("Text", heavy white letters with a black outline). */
    fun addText() {
        insertElement(
            Element(
                id = Ids.new("tx"), name = "Text", kind = ElementKind.TEXT,
                transform = com.subspace.stickerlab.data.Transform(size = 0.6f),
            ),
        )
    }

    fun addShape(shape: Int = com.subspace.stickerlab.data.ShapeSpecs.STAR) {
        insertElement(
            Element(
                id = Ids.new("sh"), name = "Shape", kind = ElementKind.SHAPE,
                transform = com.subspace.stickerlab.data.Transform(size = 0.4f),
                shape = mapOf("shape" to shape.toFloat()),
            ),
        )
    }

    /** A new Texture with an empty drawing; returns its id. */
    fun addTexture(): String = Ids.new("tx").also { id ->
        insertElement(
            Element(
                id = id, name = "Texture", kind = ElementKind.TEXTURE, art = com.subspace.stickerlab.art.ArtDoc(),
                transform = com.subspace.stickerlab.data.Transform(size = 0.6f),
            ),
        )
    }

    // ---- speed curves --------------------------------------------------------------------

    /** Speed curve of motion [which] ("path", "recorded" or a motion name like "bounce") of [el]. */
    fun curveOf(el: Element, which: String): com.subspace.stickerlab.data.TimeCurve = when {
        which == "time" -> el.fakeTime.curve
        which.startsWith("fx:") -> el.mod(which.removePrefix("fx:"))?.timing ?: com.subspace.stickerlab.data.TimeCurve()
        else -> motionCurve(el, which)
    }

    private fun motionCurve(el: Element, which: String): com.subspace.stickerlab.data.TimeCurve = when (which) {
        "path" -> el.motion.path.timing
        "recorded" -> el.motion.recorded.timing
        else -> el.motion.fx(which).timing
    }

    /** Cycles per loop of motion [which] (what a per-cycle curve repeats with). */
    fun cyclesOf(el: Element, which: String): Int = if (which == "time") el.fakeTime.repeats.coerceAtLeast(1) else if (which.startsWith("fx:")) {
        kotlin.math.abs(el.mod(which.removePrefix("fx:"))?.i("speed") ?: 1).coerceAtLeast(1)
    } else when (which) {
        "path" -> el.motion.path.repeats
        "recorded" -> el.motion.recorded.repeats
        else -> kotlin.math.abs(el.motion.fx(which).speed)
    }.coerceAtLeast(1)

    private fun withCurve(mo: com.subspace.stickerlab.data.MotionSettings, which: String, c: com.subspace.stickerlab.data.TimeCurve) = when (which) {
        "path" -> mo.copy(path = mo.path.copy(timing = c))
        "recorded" -> mo.copy(recorded = mo.recorded.copy(timing = c))
        else -> mo.withFx(which, mo.fx(which).copy(timing = c))
    }

    /** Sets a speed curve; [live] = while dragging (no undo step yet). */
    fun setCurve(elId: String, which: String, c: com.subspace.stickerlab.data.TimeCurve, live: Boolean) {
        val f: (AnimDoc) -> AnimDoc = { d ->
            d.updateElement(elId) { e ->
                if (which == "time") e.copy(fakeTime = e.fakeTime.copy(curve = c))
                else if (which.startsWith("fx:")) e.updateMod(which.removePrefix("fx:")) { it.copy(timing = c) }
                else e.copy(motion = withCurve(e.motion, which, c))
            }
        }
        if (live) update(f) else edit(f)
    }

    /** Copies the speed curve of [which] (a motion, or "fx:<id>" for an effect) of [el] into the clipboard. */
    fun copyCurve(el: Element, which: String) {
        val c = curveOf(el, which)
        val what = if (which.startsWith("fx:")) el.mod(which.removePrefix("fx:"))?.title ?: "Effect"
        else when (which) { "time" -> "Fake time"; "path" -> "Linear Path"; "recorded" -> "Recorded"; else -> com.subspace.stickerlab.data.MotionSpecs.spec(which)?.label ?: which }
        clipboard.put(ClipEntry(ClipKind.CURVE, "${el.name.ifBlank { el.kind.label }} › $what speed curve", "", projectId, curve = c))
        showMessage("Speed curve copied")
    }

    /** The last copied speed curve, if any. */
    fun copiedCurve(): com.subspace.stickerlab.data.TimeCurve? = clipboard.latest(ClipKind.CURVE)?.curve

    /** Pastes the last copied speed curve onto [which] of [elId]. */
    fun pasteCurve(elId: String, which: String) {
        val c = copiedCurve() ?: return
        setCurve(elId, which, c, live = false)
        showMessage("Speed curve pasted")
    }

    /** The same speed curve for every timed effect of [elId]. */
    fun curveForAllEffects(elId: String, c: com.subspace.stickerlab.data.TimeCurve) {
        edit { d -> d.updateElement(elId) { e -> e.copy(mods = e.mods.map { if (it.spec.timed) it.copy(timing = c) else it }) } }
        showMessage("Speed curve used for every animated effect of this element")
    }

    /** The same speed curve for every motion of [elId]. */
    fun curveForAll(elId: String, c: com.subspace.stickerlab.data.TimeCurve) {
        edit { d ->
            d.updateElement(elId) { e ->
                var mo = e.motion
                for (n in com.subspace.stickerlab.data.MotionSettings.FX_NAMES + listOf("path", "recorded")) mo = withCurve(mo, n, c)
                e.copy(motion = mo)
            }
        }
        showMessage("Speed curve used for every motion of this element")
    }

    /** A new Background under the selected element (nothing selected: at the bottom of the scene), selected: empty (its look is added in the Effects tab). */
    fun addBackground() {
        val el = Element(id = Ids.new("bg"), name = "Panel", kind = ElementKind.BACKGROUND)
        if (_ui.value.doc.elements.any { it.id == _ui.value.selected?.id }) { insertElement(el); return }
        edit { d -> d.copy(elements = com.subspace.stickerlab.data.NewElements.named(d, listOf(el)) + d.elements) }
        select(el.id)
    }

    fun addFolder() = insertElement(Element(id = Ids.new("fo"), name = "Folder", kind = ElementKind.FOLDER))

    /** Duplicates [id] together with everything inside it. */
    fun duplicateElement(id: String) {
        if (id == AnimDoc.CAMERA_ID) return
        val d = _ui.value.doc
        val src = d.element(id) ?: return
        val subtree = d.elements.filter { d.isInside(it.id, id) }
        val ids = subtree.associate { it.id to Ids.new(it.kind.name.take(2).lowercase()) }
        val copies = subtree.map { e ->
            e.copy(
                id = ids.getValue(e.id),
                parentId = if (e.id == id) e.parentId else ids[e.parentId] ?: e.parentId,
                particleSprite = ids[e.particleSprite] ?: e.particleSprite,
                fieldsFrom = ids[e.fieldsFrom] ?: e.fieldsFrom,
                particleEmitter = ids[e.particleEmitter] ?: e.particleEmitter,
                // a linked element keeps the source's effect ids (its own settings are kept by them); it stays linked,
                // with the same settings unlinked
                mods = if (e.linkedTo != null) e.mods else e.mods.map { it.copy(id = Ids.new("fx"), cutElement = ids[it.cutElement] ?: it.cutElement, maskElement = ids[it.maskElement] ?: it.maskElement) },
            )
        }.let { com.subspace.stickerlab.data.NewElements.named(d, it) }
        edit { doc ->
            val list = doc.elements.toMutableList()
            list.addAll(list.indexOfFirst { it.id == id } + 1, copies)
            doc.copy(elements = list)
        }
        select(ids.getValue(src.id))
    }

    /**
     * Deletes [id]. Its children move up to its parent and stay where they are on screen, or are
     * deleted too with [withContent]. Anchors on deleted elements stay where they are (in the frame).
     */
    fun deleteElement(id: String, withContent: Boolean = false) {
        if (id == AnimDoc.CAMERA_ID) return
        val d = _ui.value.doc
        val el = d.element(id) ?: return
        val gone = if (withContent) d.elements.filter { d.isInside(it.id, id) }.map { it.id }.toSet() else setOf(id)
        val ev = currentEval(d)
        val size = previewSize(d).toFloat()
        edit { doc ->
            val kept = doc.elements.filter { it.id !in gone }.map { e ->
                if (e.parentId == id) e.copy(parentId = el.parentId, transform = keepPlace(doc, e, el.parentId, ev)) else e
            }
            doc.copy(
                elements = kept,
                anchors = doc.anchors.map { a ->
                    if (a.elementId !in gone) a else {
                        val w = ev.anchorWorld(a.id)
                        a.copy(elementId = null, x = (w?.x ?: (size / 2f)) / size, y = (w?.y ?: (size / 2f)) / size)
                    }
                },
            ).let { Links.prune(it) }
        }
        if (_ui.value.selectedId in gone) select(el.parentId?.takeIf { _ui.value.doc.element(it) != null } ?: _ui.value.doc.elements.lastOrNull()?.id)
    }

    /**
     * Moves an element one step in the drawing order among its siblings (up = toward the front).
     * Next to a sibling with another z it takes over that z. Its children go with it.
     */
    fun moveElement(id: String, up: Boolean) {
        val d = _ui.value.doc
        val el = d.element(id) ?: return
        val sib = d.layerOrder(d.element(el.parentId)?.takeIf { !d.isInside(it.id, id) }?.id)
        val k = sib.indexOfFirst { it.id == id }
        val other = sib.getOrNull(if (up) k + 1 else k - 1) ?: return
        dropOn(id, other.id, if (up) DropZone.ABOVE else DropZone.BELOW)
    }

    /**
     * Drag and drop in the hierarchy: [id] goes into [targetId] (in front of its content), or next
     * to it as a sibling (ABOVE = in front of it, BELOW = behind it, taking over its z). Keeps
     * where it is on screen when it changes its parent.
     */
    fun dropOn(id: String, targetId: String, zone: DropZone) {
        if (id == AnimDoc.CAMERA_ID || targetId == AnimDoc.CAMERA_ID) return
        val d = _ui.value.doc
        val el = d.element(id) ?: return
        val target = d.element(targetId) ?: return
        if (d.isInside(targetId, id)) {
            if (targetId != id) showMessage("Can't move an element into itself or its children"); return
        }
        if (zone == DropZone.INTO) { setParent(id, targetId); return }
        val parentId = d.element(target.parentId)?.takeIf { !d.isInside(it.id, target.id) }?.id
        val oldParent = d.element(el.parentId)?.takeIf { !d.isInside(it.id, id) }?.id
        edit { doc ->
            var e = doc.element(id)!!
            if (parentId != oldParent || e.parentBone != null) e = e.copy(parentId = parentId, parentBone = null).let { it.copy(transform = keepPlace(doc, it, parentId)) }
            if (parentId != null) e = e.withZ(target.z)
            val list = doc.elements.filter { it.id != id }.toMutableList()
            val i = list.indexOfFirst { it.id == targetId }
            list.add(if (zone == DropZone.ABOVE) i + 1 else i, e)
            doc.copy(elements = list)
        }
    }

    fun rename(id: String, name: String) = edit { it.updateElement(id) { e -> e.copy(name = name.trim()) } }

    // ---- linked elements ----------------------------------------------------------------------

    /**
     * A linked copy of [id] right above it: takes everything from it live except its transform (its
     * own place). Single settings can be unlinked later ([unlinkSetting]).
     */
    fun createLinkedElement(id: String) {
        if (id == AnimDoc.CAMERA_ID) return
        val src = _ui.value.doc.element(id) ?: return
        val copy = src.copy(
            id = Ids.new(src.kind.name.take(2).lowercase()),
            name = src.name.ifBlank { src.kind.label } .let { n -> com.subspace.stickerlab.data.NewElements.freeName("$n (linked)", _ui.value.doc.elements.map { it.name }) },
            linkedTo = src.id, unlinked = emptySet(), collapsed = false,
        )
        edit { doc ->
            val list = doc.elements.toMutableList()
            list.add(list.indexOfFirst { it.id == id } + 1, copy)
            doc.copy(elements = list)
        }
        select(copy.id)
        showMessage("Linked to ${src.name.ifBlank { src.kind.label }}: all but the transform follows it")
    }

    /** The linked element's setting at [path] is kept its own from now on. */
    fun unlinkSetting(path: String) {
        val elId = Props.elementOf(path) ?: return
        val rel = com.subspace.stickerlab.data.LinkedElements.rel(path) ?: return
        edit { it.updateElement(elId) { e -> e.copy(unlinked = e.unlinked + rel) } }
    }

    /** The linked element's setting at [path] (and everything in it) follows the source again. */
    fun relinkSetting(path: String) {
        val elId = Props.elementOf(path) ?: return
        val rel = com.subspace.stickerlab.data.LinkedElements.rel(path) ?: return
        edit { it.updateElement(elId) { e -> e.copy(unlinked = e.unlinked.filter { k -> k != rel && !k.startsWith("$rel/") }.toSet()) } }
    }

    /** [id] is no longer a linked element: it keeps what it shows now as its own. */
    fun unlinkElement(id: String) {
        edit { it.updateElement(id) { e -> e.copy(linkedTo = null, unlinked = emptySet()) } }
        showMessage("Unlinked: everything is its own now")
    }

    /** Z offset from the parent; 0 is skipped (the step jumps over it). */
    fun setZ(id: String, z: Int) = edit { it.updateElement(id) { e -> e.withZ(z) } }

    /**
     * Transform of [el] that keeps it where it is on screen (position, rotation and scale) once it
     * hangs below [newParentId] (null = top level; folders count as their own parent's space).
     */
    private fun keepPlace(doc: AnimDoc, el: Element, newParentId: String?, ev0: SceneEval? = null): Transform {
        val tr = el.transform
        if (el.kind.folderLike) return tr
        val ev = ev0 ?: currentEval(doc)
        val size = previewSize(doc).toFloat()
        val rest = ev.state(el.id)?.rest ?: return tr
        val target = doc.element(newParentId)
        val space = target?.let { if (it.kind.hasSpace) it else doc.spaceParent(it) }
        val local = Matrix(rest)
        if (space != null) {
            local.postConcat(MatrixMath.inverse(ev.childSpace(space.id, tr.followMove, tr.followScale, tr.followRotate, el)))
        }
        // the position is where the anchor would be without rotation / scale (see [SceneEval.rest])
        val px = if (el.pivot.on) el.pivot.x * size else 0f
        val py = if (el.pivot.on) el.pivot.y * size else 0f
        val c = MatrixMath.map(local, px, py).let { PointF(it.x - px, it.y - py) }
        val off = if (space != null) 0.5f else 0f
        return tr.copy(
            x = c.x / size + off, y = c.y / size + off,
            rotation = MatrixMath.rotation(local), scale = MatrixMath.scale(local).coerceAtLeast(0.01f),
        )
    }

    /** Attaches [id] to [parentId] (null = top level), keeping where it is on screen. */
    fun setParent(id: String, parentId: String?) {
        if (id == AnimDoc.CAMERA_ID || parentId == AnimDoc.CAMERA_ID) return
        val d = _ui.value.doc
        if (parentId != null && (parentId == id || d.isInside(parentId, id))) {
            showMessage("Can't attach an element to itself or its children"); return
        }
        edit { doc ->
            doc.updateElement(id) { el -> el.copy(parentId = parentId, parentBone = null).let { it.copy(transform = keepPlace(doc, it, parentId)) } }.let { nd ->
                // in front of its new siblings
                val list = nd.elements.toMutableList()
                val e = list.removeAt(list.indexOfFirst { it.id == id }); list += e
                nd.copy(elements = list)
            }
        }
    }

    // ---- force fields (particles and bone physics) -------------------------------------------------

    /** A new force field of [kind] ([com.subspace.stickerlab.data.ForceFields.KINDS]) on element [elId], at its center; returns its id. */
    fun addForceField(elId: String, kind: Int): String {
        val f = com.subspace.stickerlab.data.ForceField(kind = kind, strength = if (kind == com.subspace.stickerlab.data.ForceFields.TURBULENCE) 0.3f else 0.5f)
        edit { d -> d.updateElement(elId) { e -> e.copy(forceFields = e.forceFields + f) } }
        return f.id
    }

    fun updateForceField(elId: String, id: String, live: Boolean = false, f: (com.subspace.stickerlab.data.ForceField) -> com.subspace.stickerlab.data.ForceField) {
        val g: (AnimDoc) -> AnimDoc = { d -> d.updateElement(elId) { e -> e.copy(forceFields = e.forceFields.map { if (it.id == id) f(it) else it }) } }
        if (live) update(g) else edit(g)
    }

    /** The fields a particle system has of its own (older projects, some presets) become an element inside it, that only acts on it. */
    fun ownFieldsToHierarchy(elId: String) = edit { d ->
        val el = d.element(elId)?.takeIf { it.forceFields.isNotEmpty() } ?: return@edit d
        // (how much the system takes of the hierarchy's fields counts for it from now on; one that took none only takes this one)
        val pull = el.particle("fieldPull"); val none = kotlin.math.abs(pull) < 0.01f
        // (its own ones grow with the system, the hierarchy's are as strong as they say)
        val grown = currentEval(d).state(elId)?.world?.let { com.subspace.stickerlab.anim.MatrixMath.scale(it) } ?: 1f
        val field = Element(
            id = Ids.new("fo"), name = "Fields of " + el.name.ifBlank { el.kind.label }, kind = ElementKind.FORCE_FIELD, parentId = elId, fieldLocal = true,
            affects = com.subspace.stickerlab.data.Affects.PARTICLES, forceFields = el.forceFields.map { it.copy(strength = it.strength * grown / if (none) 1f else pull) },
        )
        val at = d.elements.indexOfFirst { it.id == elId }
        d.copy(elements = d.elements.take(at) + el.copy(
            forceFields = emptyList(), particles = if (none) el.particles + ("fieldPull" to 1f) else el.particles,
            fieldsFrom = if (none) elId else el.fieldsFrom,
        ) + field + d.elements.drop(at + 1))
    }

    fun removeForceField(elId: String, id: String) = edit { d -> d.updateElement(elId) { e -> e.copy(forceFields = e.forceFields.filter { it.id != id }) } }

    // ---- effects (modifiers) ---------------------------------------------------------------

    /**
     * Set by an effect's + button: the effect [addMod] / [tryEffect] / [addBackground] add next goes right under
     * the effect with this id in the list (applied just before it) instead of on top. Cleared when the add menu closes.
     */
    @Volatile var insertBelow: String? = null

    /** [mods] with [mod] added: on top (the end), or under [insertBelow]'s effect when that is in the list. */
    private fun withMod(mods: List<Effect>, mod: Effect): List<Effect> {
        val at = insertBelow?.let { id -> mods.indexOfFirst { it.id == id } } ?: -1
        return if (at < 0) mods + mod else mods.toMutableList().apply { add(at, mod) }
    }

    fun addMod(type: EffectType) {
        if (type == EffectType.BEND) { addBones(); return }
        val el = _ui.value.selected ?: return
        val mod = withNewBlend(newFx(type).let { m -> if (el.kind == ElementKind.PARTICLES) m.copy(space = com.subspace.stickerlab.data.EffectSpace.SYSTEM) else m })
        editSel { it.copy(mods = withMod(it.mods, mod)) }
        // a new effect's card starts open
        com.subspace.stickerlab.ui.common.Folds.set("fx/${el.id}/${mod.id}", true)
        // a new Bend / Jiggle starts with placing the joints
        if (type == EffectType.BEND && el.boneSystem.joints.isEmpty()) openBoneEditor(el.id)
    }

    /** An imported shader ([EffectType.SHADER_FX], docs/shader-import.md) added to the selected element. */
    fun addShader(def: com.subspace.stickerlab.data.ShaderDef) {
        val el = _ui.value.selected ?: return
        val mod = withNewBlend(Effect.create(EffectType.SHADER_FX).copy(shader = def, label = def.name))
        editSel { it.copy(mods = withMod(it.mods, mod)) }
        com.subspace.stickerlab.ui.common.Folds.set("fx/${el.id}/${mod.id}", true)
    }

    /** A Background effect of variation [style] (a menu entry, see [com.subspace.stickerlab.data.ScreenStyles]): its name and colors. */
    internal fun backgroundMod(style: Int): Effect = com.subspace.stickerlab.data.ScreenStyles.mod(style)

    /** The blend mode effects added (or tried) from the add-effect menu get; null = each effect's own. */
    val newFxBlend = MutableStateFlow<com.subspace.stickerlab.data.ModBlend?>(null)

    /** [m] with the add menu's blend mode, if one is set. */
    /** A new effect of [type]; a Grab write with a name of its own. */
    private fun newFx(type: EffectType): Effect = Effect.create(type).let {
        if (type == EffectType.GRAB_PASS) it.copy(text = com.subspace.stickerlab.data.Grabs.newName(_ui.value.doc))
        // a mask: of the children if it has any, else of the layer behind
        else if (type == EffectType.MASK) _ui.value.let { u ->
            val kids = u.selected?.let { e -> com.subspace.stickerlab.data.Masks.layers(u.doc, com.subspace.stickerlab.data.Masks.CHILDREN, e.id) }.orEmpty()
            if (kids.isEmpty()) it else it.copy(params = it.params + (com.subspace.stickerlab.data.Masks.SOURCE to com.subspace.stickerlab.data.Masks.FROM_CHILDREN.toFloat()))
        }
        else it
    }

    private fun withNewBlend(m: Effect): Effect = newFxBlend.value?.let { m.copy(blend = it) } ?: m

    /** Sets the add menu's blend mode; the effect being tried takes it at once. */
    fun setNewFxBlend(b: com.subspace.stickerlab.data.ModBlend?) {
        newFxBlend.value = b
        val (elId, what) = _trying.value ?: return
        // tried in an Effects node: there
        triedStackFx()?.let { setTriedStackFx(it.copy(blend = b ?: it.spec.blend)); return }
        if (!what.startsWith("fx:")) return
        update { d -> d.updateElement(elId) { e -> e.updateMod(what.removePrefix("fx:")) { it.copy(blend = b ?: it.spec.blend) } } }
    }

    /** The effect being tried, as what a menu of the blend [modes] sets (its previews); null = none tried. */
    fun triedBlend(modes: List<com.subspace.stickerlab.data.ModBlend>): BlendTarget? = _trying.value?.let { (e, w) ->
        if (w.startsWith("fx:")) BlendTarget.Fx(e, w.removePrefix("fx:"), modes)
        else stackTried(e, w)?.let { (t, id) -> BlendTarget.StackFx(e, t.modId, t.node, id, modes) }
    }

    /** Effects › Backgrounds: adds variation [style] to the selected element (also to a Background: effects stack). */
    fun addBackground(style: Int) {
        val el = _ui.value.selected ?: return
        val mod = withNewBlend(backgroundMod(style))
        editSel { it.copy(mods = withMod(it.mods, mod)) }
        com.subspace.stickerlab.ui.common.Folds.set("fx/${el.id}/${mod.id}", true)
    }

    /** A background variation [style] as an effect of Effects node [t]: tried for a look (shown on the preview). */
    fun tryStackBackground(t: StackTarget, style: Int) {
        discardTry()
        val fx = withNewBlend(backgroundMod(style)).also { com.subspace.stickerlab.ui.common.Folds.set(NodeStack.foldKey(it), true) }
        update(stackEdit(t) { it + fx })
        _trying.value = t.elId to "st:${t.modId}/${t.node}/${fx.id}"
    }

    /** A background variation [style] added to Effects node [t] (one undo step). */
    fun addStackBackground(t: StackTarget, style: Int) {
        val fx = withNewBlend(backgroundMod(style)).also { com.subspace.stickerlab.ui.common.Folds.set(NodeStack.foldKey(it), true) }
        edit(stackEdit(t) { it + fx })
    }

    /** Holding a background in the add menu: added for a look (the previous one tried goes). */
    fun tryBackground(style: Int) {
        discardTry()
        val el = _ui.value.selected ?: return
        val mod = withNewBlend(backgroundMod(style))
        com.subspace.stickerlab.anim.CpuTry.target = el.id to mod.id
        update { d -> d.updateElement(el.id) { it.copy(mods = withMod(it.mods, mod)) } }
        _trying.value = el.id to "fx:${mod.id}"
    }

    /** The background variation being tried (null = none, or another effect). */
    fun triedBackground(): Int? = _trying.value?.let { (e, w) ->
        if (w.startsWith("st:")) return@let stackTried(e, w)?.let { (t, id) ->
            _ui.value.doc.element(e)?.mods?.firstOrNull { it.id == t.modId }?.graph?.node(t.node)?.mods?.firstOrNull { it.id == id }
                ?.takeIf { it.type == EffectType.BACKGROUND }?.let(com.subspace.stickerlab.data.ScreenStyles::entry)
        }
        if (!w.startsWith("fx:")) return@let null
        _ui.value.doc.element(e)?.mod(w.removePrefix("fx:"))?.takeIf { it.type == EffectType.BACKGROUND }?.let(com.subspace.stickerlab.data.ScreenStyles::entry)
    }

    /** Marks [key] ([com.subspace.stickerlab.data.Favorites]) as a favorite of the add menus, or no longer; null (nothing tried): says how. */
    fun toggleFavorite(key: String?) {
        if (key == null) showMessage("Tap one to try it, then the star makes it a favorite. Hold the star: favorites first.")
        else appPrefs.update { it.toggleFavorite(key) }
    }

    /** Add menus: the favorites listed first, or only marked where they are. */
    fun toggleFavoritesFirst() {
        appPrefs.update { it.copy(favoritesFirst = !it.favoritesFirst) }
        showMessage(if (appPrefs.settings.value.favoritesFirst) "Favorites are listed first" else "Favorites are only marked with a star")
    }

    /** Live previews of the background variations (Effects › Backgrounds), by variation. */
    private val _bgThumbs = MutableStateFlow<Map<Int, com.subspace.stickerlab.anim.FrameStrip>>(emptyMap())
    val bgThumbs: StateFlow<Map<Int, com.subspace.stickerlab.anim.FrameStrip>> = _bgThumbs.asStateFlow()
    private var bgThumbJob: kotlinx.coroutines.Job? = null

    /** Renders a short loop of every background variation (once; they do not depend on the element). */
    fun requestBgThumbs() {
        val bs = com.subspace.stickerlab.anim.BgStyles
        if (_bgThumbs.value.size >= bs.size || bgThumbJob?.isActive == true) return
        bgThumbJob = viewModelScope.launch(Dispatchers.Default) {
            val have = _bgThumbs.value.toMutableMap()
            for (i in 0 until bs.size) {
                if (i in have) continue
                here()
                kotlinx.coroutines.yield()
                // kept on disk: drawn once per app version
                val frames = com.subspace.stickerlab.anim.StylePreviews.background(ctx, i) ?: continue
                have[i] = frames
                // a few at a time: fewer updates of the menu
                if (i % 4 == 3 || i == bs.size - 1) _bgThumbs.value = have.toMap()
            }
            _bgThumbs.value = have.toMap()
        }
    }

    // ---- trying an effect / motion from the add menus (hold = preview) ----------------------

    /** What is being tried from an add menu: element, and an effect id ("fx:") or a motion name ("mo:"). */
    /** The particle shape / trail texture menu: null = closed, else its tab (0 shapes, 1 trail textures). */
    private val _shapeMenu = MutableStateFlow<Int?>(null)
    val shapeMenu: StateFlow<Int?> = _shapeMenu.asStateFlow()
    /** The shape of a particle the menu picks for ([com.subspace.stickerlab.data.ParticleLayer.id]; empty = the system's own). */
    var shapeLayer = ""
        private set
    /** Which of a system's different particles its Shape settings show: the system, and the particle ([com.subspace.stickerlab.data.ParticleStack.kinds]). */
    private val shownKind = androidx.compose.runtime.mutableStateOf("" to "")
    var particleKind: Pair<String, String>
        get() = shownKind.value
        set(v) { shownKind.value = v }
    fun openShapeMenu(tab: Int, layer: String = "") { shapeLayer = layer; _shapeMenu.value = tab }
    /** Another tab of the open menu, for the same shape. */
    fun shapeMenuTab(tab: Int) { _shapeMenu.value = tab }
    fun closeShapeMenu() { _shapeMenu.value = null }

    // ---- the menu of new particle systems ---------------------------------------------------

    private val _particleMenu = MutableStateFlow(false)
    val particleMenu: StateFlow<Boolean> = _particleMenu.asStateFlow()
    fun openParticleMenu() { discardTry(); particleInto = null; _particleMenu.value = true }

    /** Set: the menu changes this system (as it was when the menu opened) instead of adding one. */
    var particleInto: Element? = null
        private set
    /** The same menu for the selected particle system: what is picked replaces its settings. */
    fun openParticleMenuFor(el: Element) { discardTry(); particleInto = _ui.value.doc.element(el.id) ?: return; _particleMenu.value = true }
    /** Closes it; the system tried stays ([keep]) or is taken out again. */
    fun closeParticleMenu(keep: Boolean) {
        if (triedParticles() != null) { if (keep) keepTry() else discardTry() }
        _particleMenu.value = false
    }

    private class ParticleTry(val name: String, val selected: String?, val folded: Boolean)
    /** The particle system being tried: its name in the menu, what was selected before it and if that was a folded folder. */
    private var particleTry: ParticleTry? = null

    /** The ready-made particle system being tried (null = none). */
    fun triedParticles(): String? = particleTry?.name?.takeIf { _trying.value?.second?.let { it.startsWith("px:") || it.startsWith("pr:") } == true }

    /**
     * Ready-made particle system [name] added under the selected element for a look (the previous one tried goes), or its
     * settings put on the system the menu was opened for ([particleInto]).
     */
    fun tryParticles(name: String) {
        discardTry()
        particleInto?.let { was ->
            val from = com.subspace.stickerlab.data.ParticlePresets.element(name, was.id)
            particleTry = ParticleTry(name, was.id, false)
            update { d -> d.updateElement(was.id) { com.subspace.stickerlab.data.ParticlePresets.onto(it, from) } }
            _playing.value = true
            _trying.value = was.id to "pr:$name"
            return
        }
        val sel = _ui.value.selected
        val el = com.subspace.stickerlab.data.ParticlePresets.element(name, Ids.new("px"))
        particleTry = ParticleTry(name, sel?.id, sel?.collapsed == true)
        update { d -> com.subspace.stickerlab.data.NewElements.under(d, el, sel?.id) }
        select(el.id)
        _playing.value = true
        _trying.value = el.id to "px:$name"
    }

    private val _particleThumbs = MutableStateFlow<Map<String, com.subspace.stickerlab.anim.FrameStrip>>(emptyMap())
    /** Live previews of the ready-made particle systems, by name. */
    val particleThumbs: StateFlow<Map<String, com.subspace.stickerlab.anim.FrameStrip>> = _particleThumbs.asStateFlow()
    private var particleThumbJob: Job? = null

    fun requestParticleThumbs() {
        val names = com.subspace.stickerlab.data.ParticlePresets.names
        if (_particleThumbs.value.size == names.size || particleThumbJob?.isActive == true) return
        particleThumbJob = viewModelScope.launch(Dispatchers.Default) {
            for (n in names) {
                if (n in _particleThumbs.value) continue
                here()
                kotlinx.coroutines.yield()
                val frames = com.subspace.stickerlab.anim.StylePreviews.particles(ctx, n) ?: continue
                _particleThumbs.update { it + (n to frames) }
            }
        }
    }

    fun releaseParticleThumbs() { particleThumbJob?.cancel(); _particleThumbs.value = emptyMap() }

    private val _trying = MutableStateFlow<Pair<String, String>?>(null)
    val trying: StateFlow<Pair<String, String>?> = _trying.asStateFlow()

    // ---- variants of effects -------------------------------------------------------------

    private val presetStore by lazy { com.subspace.stickerlab.data.FxPresetStore(java.io.File(ctx.filesDir, "fx_presets.json")) }
    /** The user's saved variants. */
    val savedFx: StateFlow<List<com.subspace.stickerlab.data.SavedFx>> get() = presetStore.saved

    fun saveVariant(name: String, mod: Effect) {
        presetStore.add(name, mod)
        showMessage("Saved “$name” to this effect's variants")
    }

    fun removeVariant(id: String) = presetStore.remove(id)

    /** Effect [modId] of [elId] set to variant [to]: live while it is only being tried, else one undo step. */
    fun applyVariant(elId: String, modId: String, to: com.subspace.stickerlab.data.FxVariant) {
        val f = { d: AnimDoc -> d.updateElement(elId) { e -> e.updateMod(modId) { com.subspace.stickerlab.data.FxVariants.apply(it, to) } } }
        if (_trying.value == elId to "fx:$modId") update(f) else edit(f)
    }

    /** The effect whose variants the add menu shows when [type]'s tile is held: a new one, [stack] = for that Effects node; null (it says why) = there is nothing to show. */
    fun variantsBase(type: EffectType, stack: StackTarget?): Effect? {
        if (com.subspace.stickerlab.data.FxVariants.count(type, savedFx.value) == 0) { showMessage("${com.subspace.stickerlab.data.EffectSpecs.spec(type).label} has no variants yet. Save one from its … menu."); return null }
        if (stack != null && type in NodeStack.NOT_IN_STACK) { showMessage("Node effects, Grab write effects and Bones can't go in an Effects node."); return null }
        return if (stack != null) NodeStack.create(type) else placed(newFx(type))
    }

    /** The same for the background of menu entry [style]. */
    fun variantsBaseOf(style: Int): Effect? = backgroundMod(style).takeIf { com.subspace.stickerlab.data.FxVariants.of(it, savedFx.value).size > 1 }
        ?: run { showMessage("This background has no variants yet. Save one from its … menu."); null }

    /** [m] acting on the whole of a particle system, if that is what is selected. */
    private fun placed(m: Effect) = if (_ui.value.selected?.kind == ElementKind.PARTICLES) m.copy(space = com.subspace.stickerlab.data.EffectSpace.SYSTEM) else m

    /** The effect being tried, on the element or in an Effects node. */
    fun triedFx(): Effect? = _trying.value?.let { (e, w) -> if (w.startsWith("fx:")) _ui.value.doc.element(e)?.mod(w.removePrefix("fx:")) else triedStackFx() }

    /** Variant [to] of [base] ([variantsBase]) tried for a look, on the selected element or in Effects node [stack] (the one tried before goes). */
    fun tryVariant(base: Effect, to: com.subspace.stickerlab.data.FxVariant, stack: StackTarget?) {
        discardTry()
        val fx = withNewBlend(com.subspace.stickerlab.data.FxVariants.apply(base, to).copy(id = com.subspace.stickerlab.data.Ids.new("fx")))
        if (stack != null) {
            com.subspace.stickerlab.ui.common.Folds.set(NodeStack.foldKey(fx), true)
            update(stackEdit(stack) { it + fx })
            _trying.value = stack.elId to "st:${stack.modId}/${stack.node}/${fx.id}"
            return
        }
        val el = _ui.value.selected ?: return
        com.subspace.stickerlab.anim.CpuTry.target = el.id to fx.id
        update { d -> d.updateElement(el.id) { it.copy(mods = withMod(it.mods, fx)) } }
        _trying.value = el.id to "fx:${fx.id}"
        warm(WARM_TRIED_MS) { listOf(warmDoc(fx) to fx) }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val thumbThread = Dispatchers.Default.limitedParallelism(1)

    /** A small picture of the scene with effect [mod] of [elId] as variant [to]; null = it could not be drawn. */
    suspend fun variantThumb(elId: String, mod: Effect, to: com.subspace.stickerlab.data.FxVariant): ImageBitmap? = withContext(thumbThread) {
        val doc = _ui.value.doc
        val made = com.subspace.stickerlab.data.FxVariants.apply(mod, to)
        // (as the effects' previews: on the sample picture, unless they are drawn on the image)
        // (a background always alone: the image would hide most of it)
        if (cachedEffectsOnly || com.subspace.stickerlab.anim.StylePreviews.ownGround(made.type)) { 
            // (kept: a list of all of them is scrolled up and down)
            val key = made.copy(id = "")
            synchronized(variantThumbs) { variantThumbs[key] }?.let { return@withContext it }
            here()
            return@withContext com.subspace.stickerlab.anim.StylePreviews.variant(ctx, made)?.asImageBitmap()?.also { synchronized(variantThumbs) { variantThumbs[key] = it } }
        }
        val el = doc.element(elId) ?: return@withContext null
        // (without another one that is only being tried)
        val tried = _trying.value?.takeIf { it.first == elId }?.second?.removePrefix("fx:")
        val mods = if (el.mods.any { it.id == mod.id }) el.mods.map { if (it.id == mod.id) made else it } else el.mods.filter { it.id != tried } + made
        val shown = doc.updateElement(elId) { it.copy(mods = mods) }
        here()
        runCatching {
            val n = shown.output.frames.coerceAtLeast(1)
            FrameRenderer(VARIANT_THUMB, allowGpu = false).render(previewCache, shown, n / 3, n, false).asImageBitmap()
        }.getOrNull()
    }

    /** [variantThumb]s on the sample picture, the latest ones. */
    private val variantThumbs = object : LinkedHashMap<Effect, ImageBitmap>(64, 0.75f, true) { override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Effect, ImageBitmap>?) = size > 300 }

    /** The pictures of [ModeTiles]: a sample effect each, kept while the editor is open (the oldest go). */
    private val modeThumbs = object : LinkedHashMap<Pair<Any, Any>, ImageBitmap>(32, 0.75f, true) { override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<Any, Any>, ImageBitmap>?) = size > 96 }

    /** [mod] on the sample picture, its middle (what the picture shows is how the effect builds it, not the whole of it); [whole]: all of it, as for a frame. */
    suspend fun modeThumb(mod: Effect, whole: Boolean = false): ImageBitmap? {
        val key = (mod.type to mod.params) to (mod.colors to whole)
        synchronized(modeThumbs) { modeThumbs[key] }?.let { return it }
        return withContext(thumbThread) {
            here()
            com.subspace.stickerlab.anim.StylePreviews.variant(ctx, mod)?.let { b ->
                if (whole) return@let b.asImageBitmap()
                val w = b.width * 5 / 8; val h = b.height * 5 / 8
                android.graphics.Bitmap.createBitmap(b, (b.width - w) / 2, (b.height - h) / 2, w, h).asImageBitmap()
            }?.also { synchronized(modeThumbs) { modeThumbs[key] = it } }
        }
    }

    /** Holding an effect in the add menu: added to the selected element for a look (the previous one tried goes). */
    fun tryEffect(type: EffectType) {
        if (type == EffectType.BEND) return
        discardTry()
        val el = _ui.value.selected ?: return
        val mod = withNewBlend(newFx(type).let { m -> if (el.kind == ElementKind.PARTICLES) m.copy(space = com.subspace.stickerlab.data.EffectSpace.SYSTEM) else m })
        com.subspace.stickerlab.anim.CpuTry.target = el.id to mod.id
        update { d -> d.updateElement(el.id) { it.copy(mods = withMod(it.mods, mod)) } }
        _trying.value = el.id to "fx:${mod.id}"
        warm(WARM_TRIED_MS) { listOf(warmDoc(mod) to mod) }
    }

    // ---- shaders made ready ([com.subspace.stickerlab.anim.ShaderWarm]) ---------------------

    private val warmThread = Dispatchers.IO.limitedParallelism(1)
    private val shaderWarm = com.subspace.stickerlab.anim.ShaderWarm()
    private var warmJob: Job? = null
    /** The effects whose tiles are in view in an add menu. */
    private val warmTiles = LinkedHashSet<EffectType>()

    /** [type]'s tile came into view in an add menu, or left it: those in view are made ready once the menu rests. */
    fun effectTile(type: EffectType, seen: Boolean) {
        if (!(if (seen) warmTiles.add(type) else warmTiles.remove(type))) return
        if (_trying.value != null) return // (what is tried goes first)
        if (warmTiles.isEmpty()) { warmJob?.cancel(); return }
        if (appPrefs.settings.value.powerSave) return
        warm(WARM_REST_MS) { warmTiles.take(WARM_TILES).filter { !it.isText && it != EffectType.BEND && it != EffectType.BACKGROUND }.map { t -> Effect.create(t).let { warmDoc(it) to it } } }
    }

    /** The effects that are off in the project, and those of hidden elements: the rest is drawn with it anyway. */
    private fun warmProject(doc: AnimDoc) {
        if (appPrefs.settings.value.powerSave) return
        val l = doc.elements.filter { it.kind.draws }.flatMap { e -> e.mods.filter { (!it.on || !e.visible) && it.type != EffectType.BEND }.map { m -> e to m.copy(on = true) } }
        if (l.isNotEmpty()) warm(WARM_PROJECT_MS) {
            l.take(WARM_TILES).map { (e, m) -> AnimDoc(version = doc.version, output = doc.output, elements = listOf(e.copy(visible = true, parentId = null, mods = listOf(m)))) to m }
        }
    }

    /** The image the add menu's previews are drawn on, alone with [fx]; null = there is none. */
    private fun warmDoc(fx: Effect): AnimDoc? {
        val u = _ui.value
        val el = u.selected?.takeIf { it.isImage && !it.placeholder } ?: u.doc.elements.firstOrNull { it.isImage && !it.placeholder } ?: return null
        val base = com.subspace.stickerlab.anim.StylePreviews.effectBase(el) ?: return null
        return AnimDoc(version = 2, output = u.doc.output, elements = listOf(base.copy(mods = listOf(fx))))
    }

    /** After [wait] ms, one after the other, never in the way of the frame on screen; a later call takes the place of an earlier one. */
    private fun warm(wait: Long, what: () -> List<Pair<AnimDoc?, Effect>>) {
        warmJob?.cancel()
        warmJob = viewModelScope.launch {
            delay(wait)
            val list = what()
            withContext(warmThread) {
                val src = ImageCache({ previews }) { el -> ceil(com.subspace.stickerlab.anim.FrameRenderer.MIN_GPU * el.transform.size * 1.3f).toInt() }
                for ((doc, fx) in list) {
                    if (doc == null || com.subspace.stickerlab.anim.ShaderWarm.isDone(fx)) continue
                    here()
                    yieldToLive()
                    kotlinx.coroutines.yield()
                    if (behindLive { shaderWarm.draw(src, doc, fx) }) delay(WARM_GAP_MS)
                }
            }
        }
    }

    /** [f] on the effects of Effects node [t] (in its Node effect's graph). */
    private fun stackEdit(t: StackTarget, f: (List<Effect>) -> List<Effect>): (AnimDoc) -> AnimDoc = { d ->
        d.updateElement(t.elId) { e ->
            e.updateMod(t.modId) { m ->
                val g = m.graph ?: com.subspace.stickerlab.data.NodeDefaults.graph
                m.copy(graph = g.withNodeMods(t.node, f(g.node(t.node)?.mods.orEmpty())))
            }
        }
    }

    /** Holding an effect in the add menu opened from an Effects node: added to the stack for a look (shown on the preview). */
    fun tryStackEffect(t: StackTarget, type: EffectType) {
        if (type in NodeStack.NOT_IN_STACK) return
        discardTry()
        val fx = withNewBlend(NodeStack.create(type))
        update(stackEdit(t) { it + fx })
        _trying.value = t.elId to "st:${t.modId}/${t.node}/${fx.id}"
    }

    /** Effect [type] added to Effects node [t] (one undo step). */
    fun addStackEffect(t: StackTarget, type: EffectType) {
        if (type in NodeStack.NOT_IN_STACK) { showMessage("Node effects, Grab write effects and Bones can't go in an Effects node."); return }
        val fx = withNewBlend(NodeStack.create(type))
        edit(stackEdit(t) { it + fx })
    }

    /** The effect being tried in an Effects node (the add menu opened from it), null = none. */
    fun triedStackFx(): Effect? = _trying.value?.let { (e, w) ->
        stackTried(e, w)?.let { (t, id) -> _ui.value.doc.element(e)?.mods?.firstOrNull { it.id == t.modId }?.graph?.node(t.node)?.mods?.firstOrNull { it.id == id } }
    }

    /** The effect tried in an Effects node set to [fx] (live: keeping it makes the undo step). */
    fun setTriedStackFx(fx: Effect) {
        val (e, w) = _trying.value ?: return
        val (t, id) = stackTried(e, w) ?: return
        if (id != fx.id) return
        update(stackEdit(t) { l -> l.map { if (it.id == id) fx else it } })
    }

    /** A tried stack effect's "st:" key: its stack and its id. */
    private fun stackTried(elId: String, what: String): Pair<StackTarget, String>? {
        if (!what.startsWith("st:")) return null
        val p = what.removePrefix("st:").split('/')
        return if (p.size == 3) StackTarget(elId, p[0], p[1]) to p[2] else null
    }

    /** What motions added (or tried) from the add-motion menu may change: position, rotation, scale. */
    val newMotionParts = MutableStateFlow(com.subspace.stickerlab.data.MotionParts())

    /** Sets [newMotionParts]; the motion being tried on the element takes it at once. */
    fun setNewMotionParts(p: com.subspace.stickerlab.data.MotionParts) {
        newMotionParts.value = p
        val (elId, what) = _trying.value ?: return
        if (what.startsWith("mo:")) update { d -> d.updateElement(elId) { it.copy(motion = it.motion.withParts(what.removePrefix("mo:"), p)) } }
    }

    /** Holding a motion in the add menu: added for a look (the previous one tried goes). */
    fun tryMotion(name: String) {
        if (name == "bones") return
        discardTry()
        val el = _ui.value.selected ?: return
        if (el.motion.has(name)) return
        if (needsDepth(el, name)) {
            depthBefore = _ui.value.doc.camera to _ui.value.cameraView
            update { d -> com.subspace.stickerlab.anim.DepthMotions.shownBy(d, name) }
            lookThroughCamera(true)
        }
        update { d -> d.updateElement(el.id) { it.copy(motion = it.motion.added(name).withParts(name, newMotionParts.value)) } }
        _playing.value = true
        _trying.value = el.id to "mo:$name"
    }

    /** The camera and the preview's camera view before a depth motion being tried switched them on; null = it did not. */
    private var depthBefore: Pair<Element, Boolean>? = null

    /** Motion [name] on [el] moves in depth, seen only through the camera's field of view. */
    private fun needsDepth(el: Element, name: String): Boolean = com.subspace.stickerlab.anim.DepthMotions.handles(name) &&
        !(el.kind == ElementKind.PARTICLES && el.motionSpace == com.subspace.stickerlab.data.EffectSpace.PER_PARTICLE)

    private fun tellDepthOn() = showMessage("Turned on the camera's field of view, so you can see the depth (Layers › Depth).")

    /** The effect / motion tried is kept (one undo step). */
    fun keepTry() {
        val t = _trying.value ?: return
        _trying.value = null
        depthBefore?.let { (cam, _) -> if (!cam.visible || cam.lensValue("fov") <= 0f) tellDepthOn(); setCameraView(true) }
        depthBefore = null
        com.subspace.stickerlab.anim.CpuTry.target = null
        commit()
        if (t.second.startsWith("pf:")) { prefabTry = null; return }
        if (t.second.startsWith("px:") || t.second.startsWith("pr:")) { particleTry = null; return }
        if (t.second.startsWith("st:")) return
        if (t.second.startsWith("fx:")) com.subspace.stickerlab.ui.common.Folds.set("fx/${t.first}/${t.second.removePrefix("fx:")}", true)
        else com.subspace.stickerlab.ui.common.Folds.set("mo/${t.first}/${t.second.removePrefix("mo:")}", true)
    }

    /** The effect / motion tried is taken away again. */
    fun discardTry() {
        val (elId, what) = _trying.value ?: return
        _trying.value = null
        com.subspace.stickerlab.anim.CpuTry.target = null
        if (what.startsWith("pf:")) {
            val was = prefabTry ?: return
            prefabTry = null
            _ui.update { it.copy(doc = was.doc) }
            select(was.selected)
            return
        }
        if (what.startsWith("pr:")) {
            particleTry = null
            particleInto?.let { was -> update { d -> d.updateElement(elId) { it.copy(particles = was.particles, particleColors = was.particleColors, particleLayers = was.particleLayers, forceFields = was.forceFields) } } }
            return
        }
        if (what.startsWith("px:")) {
            val was = particleTry
            particleTry = null
            update { d ->
                val rest = d.copy(elements = d.elements.filter { it.id != elId })
                if (was?.folded == true && was.selected != null) rest.updateElement(was.selected) { it.copy(collapsed = true) } else rest
            }
            select(was?.selected)
            return
        }
        stackTried(elId, what)?.let { (t, id) -> update(stackEdit(t) { l -> l.filter { it.id != id } }); return }
        update { d ->
            d.updateElement(elId) { e ->
                if (what.startsWith("fx:")) e.copy(mods = e.mods.filter { it.id != what.removePrefix("fx:") })
                else e.copy(motion = e.motion.removed(what.removePrefix("mo:")))
            }
        }
        // a depth motion switched the camera's field of view on
        depthBefore?.let { (cam, view) ->
            update { d -> d.updateElement(AnimDoc.CAMERA_ID) { it.copy(visible = cam.visible, lens = cam.lens) } }
            lookThroughCamera(view)
        }
        depthBefore = null
    }

    /** The type of the effect being tried (for marking it in the menu). */
    fun triedEffectType(): EffectType? = _trying.value?.let { (e, w) ->
        if (w.startsWith("fx:")) _ui.value.doc.element(e)?.mod(w.removePrefix("fx:"))?.type else triedStackFx()?.type
    }

    // ---- bone tool (Bones) ---------------------------------------------------------------

    /** Finger position of a cut / brush stroke (frame 0..1), for the overlay. */
    @Volatile private var boneFinger: Pair<Float, Float>? = null
    /** The lasso being drawn (frame 0..1). */
    @Volatile private var boneLoop: List<Pair<Float, Float>> = emptyList()
    private var dragJoint: String? = null
    private var boneLast: Pair<Float, Float>? = null
    /** Bones mode: the finger moved since it went down (else it was a tap). */
    private var boneMoved = false
    /** A finger resting on a bone or an area: several are picked from then on. */
    private var holdJob: Job? = null
    private var boneHeld = false
    private fun watchHold(pick: (BoneTool) -> BoneTool) {
        boneHeld = false
        holdJob = viewModelScope.launch {
            delay(HOLD_MS)
            if (boneMoved) return@launch
            boneHeld = true; boneLoop = emptyList(); boneFinger = null
            setBoneTool { pick(it.startMulti()) }
        }
    }
    /** The finger is up: was it a hold (done already)? */
    private fun wasHeld(): Boolean { holdJob?.cancel(); holdJob = null; return boneHeld.also { boneHeld = false } }

    /** Held and then dragged on: the bone under the finger is picked too when it hangs together with those that are, and what lies between. */
    private fun sweepBones(p: Pair<Float, Float>, pts: Map<String, Pair<Float, Float>>, boneSystem: BoneSystem) {
        val picked = _ui.value.boneTool?.pickedBones ?: return
        val hit = boneAt(p, pts, boneSystem)?.takeIf { it !in picked } ?: return
        val chain = if (picked.isEmpty()) setOf(hit) else boneSystem.chainTo(picked, hit)
        // (the one under the finger last: its values show)
        if (chain.isNotEmpty()) setBoneTool { it.copy(pickedBones = it.pickedBones + (chain - hit) + hit) }
    }

    /** A line drawn around bones picks them; a tap picks one, as ever. */
    private fun pickGesture(ev: BoneEvent, p: Pair<Float, Float>, tool: BoneTool, pts: Map<String, Pair<Float, Float>>, boneSystem: BoneSystem) {
        when (ev) {
            BoneEvent.DOWN -> { boneMoved = false; boneLast = p; boneLoop = listOf(p) }
            BoneEvent.MOVE -> {
                if (boneLast?.let { dist2(it, p) > (HIT * 0.3f).let { h -> h * h } } != false) boneMoved = true
                if (boneLoop.lastOrNull()?.let { dist2(it, p) >= 0.006f * 0.006f } != false) boneLoop = boneLoop + p
            }
            else -> {
                val loop = boneLoop; boneLoop = emptyList()
                if (!boneMoved) return setBoneTool { it.tapBone(boneAt(p, pts, boneSystem)) }
                if (loop.size < 3) return
                val inside = pts.filterValues { (x, y) -> com.subspace.stickerlab.data.StiffPart.inside(loop, x, y) }.keys
                val hit = boneSystem.bones.filter { if (tool.pickWhole) it.a in inside && it.b in inside else it.a in inside || it.b in inside }.map { it.id }
                if (hit.isEmpty() && tool.pickDraw != AreaDraw.NEW) showMessage("No bones inside the lasso") else setBoneTool { it.pick(hit, tool.pickDraw) }
            }
        }
    }

    /** The bones that go on from the picked ones are picked too, toward the tips or ([back]) toward the body. */
    fun pickAlong(back: Boolean) {
        val tool = _ui.value.boneTool ?: return
        val strands = _ui.value.doc.element(tool.elementId)?.boneSystem?.strands ?: return
        val more = tool.bones.flatMap { strands.along(it, back, tool.pickToBranch) } - tool.bones
        if (more.isNotEmpty()) setBoneTool { it.pick(more, AreaDraw.ADD) }
    }

    /** The picked bones let go, all others picked instead. */
    fun pickOthers() {
        val tool = _ui.value.boneTool ?: return
        val all = _ui.value.doc.element(tool.elementId)?.boneSystem?.bones?.map { it.id } ?: return
        setBoneTool { it.pick(all - tool.bones, AreaDraw.NEW) }
    }

    /** The bone at [p] (frame 0..1) of [boneSystem], its joints at [pts]. */
    private fun boneAt(p: Pair<Float, Float>, pts: Map<String, Pair<Float, Float>>, boneSystem: BoneSystem): String? = boneSystem.bones.mapNotNull { b ->
        val a = pts[b.a] ?: return@mapNotNull null
        val c = pts[b.b] ?: return@mapNotNull null
        b.id to segDist2(p, a, c)
    }.minByOrNull { it.second }?.takeIf { it.second < HIT * HIT }?.first

    /** Connect: the joint the drag started on. */
    @Volatile private var boneLinkFrom: String? = null
    /** The ghost picture: made once per picture (a copy, the cache may let the original go). */
    private var ghostOf: android.graphics.Bitmap? = null
    private var ghostImage: Pair<androidx.compose.ui.graphics.ImageBitmap, Float>? = null

    fun openBoneEditor(id: String) {
        startPlacing(null)
        _playing.value = false
        bonePendingTap = false
        _ui.update { it.copy(boneTool = BoneTool(id, selectedJoint = it.doc.element(id)?.boneSystem?.joints?.lastOrNull()?.id)) }
        startTestLoop()
    }

    fun closeBoneEditor() {
        commit(); tuneFrom = null; curveDrag = null; boneFinger = null; boneLoop = emptyList(); dragJoint = null; boneLinkFrom = null
        ghostOf = null; ghostImage = null
        holdJob?.cancel(); holdJob = null; boneHeld = false
        physJob?.cancel(); physJob = null; physTarget = null; _physShift.value = 0f to 0f
        animGrab = null
        testJob?.cancel(); testJob = null; _testFrame.value = null
        weightWork = null
        _ui.update { it.copy(boneTool = null) }
    }

    /**
     * Bones from the Motion tab: the Bones effect (first in the stack, so the other effects see the
     * bent picture) and the Bone Editor. An element that has one already just opens the screen.
     */
    fun addBones(id: String? = null) {
        val el = id?.let { _ui.value.doc.element(it) } ?: _ui.value.selected ?: return
        if (el.mods.none { it.type == EffectType.BEND }) {
            edit { d -> d.updateElement(el.id) { it.copy(mods = listOf(newBones()) + it.mods) } }
        } else if (el.mods.none { it.on && it.type == EffectType.BEND }) {
            edit { d -> d.updateElement(el.id) { it.copy(mods = it.mods.map { m -> if (m.type == EffectType.BEND) m.copy(on = true) else m }) } }
        }
        openBoneEditor(el.id)
    }

    /** Removes the Bones effect of [elId] (its bone system stays, for when Bones are added again). */
    fun removeBones(elId: String) {
        edit { d -> d.updateElement(elId) { it.copy(mods = it.mods.filter { m -> m.type != EffectType.BEND }) } }
        edit { Links.prune(it) }
    }

    /** The preview shows the selected element alone (or the whole scene again). */
    fun setFocusMode(on: Boolean) = _ui.update { it.copy(focusMode = on) }

    /** The preview shows the mask of effect [id] on [elId], white on black; once more: the scene again. */
    fun showMask(elId: String, id: String) {
        val on = maskShown(_ui.value) != elId to id
        _ui.update { it.copy(maskView = if (on) elId to id else null) }
        if (on) showMessage("The mask: white is kept, black is cut")
    }

    fun hideMask() = _ui.update { if (it.maskView == null) it else it.copy(maskView = null) }

    /** Whose mask the preview shows; null = the scene (also once its element is no longer selected, or it has no mask any more). */
    fun maskShown(u: EditorUi): Pair<String, String>? = u.maskView?.takeIf { (elId, id) ->
        val m = u.selected?.takeIf { it.id == elId }?.mod(id)
        u.boneTool == null && m != null && (m.type == EffectType.MASK || com.subspace.stickerlab.data.EffectMask.on(m) && com.subspace.stickerlab.data.EffectMask.offered(m))
    }

    /** [d] with only that mask to be seen; with the children where they are part of what it cuts. */
    private fun maskSolo(d: AnimDoc, f: Pair<String, String>): AnimDoc {
        val (elId, id) = f
        if (elId == d.camera.id) return d.copy(maskView = f)
        val el = d.element(elId) ?: return d
        val own = el.kind.draws && el.mod(id)?.let { com.subspace.stickerlab.data.RenderSteps.of(el, it) } == com.subspace.stickerlab.data.RenderStep.OWN
        return d.copy(maskView = f, solo = if (own) setOf(elId) else descendants(d, elId) + elId)
    }

    fun setNodeFocus(f: Pair<String, String>?) = _ui.update { if (it.nodeFocus == f) it else it.copy(nodeFocus = f) }

    /**
     * The node editor previews a node (the eye): only that element, its effects up to the Node
     * effect (what the node reads) and none after it, so the preview shows the node's result alone.
     */
    private fun nodeSolo(d: AnimDoc, f: Pair<String, String>?): AnimDoc? {
        val (elId, modId) = f ?: return null
        val el = d.element(elId) ?: return null
        val i = el.mods.indexOfFirst { it.id == modId && it.type == EffectType.NODE_FX }
        if (i < 0 || el.mods[i].graph?.view == null || !el.mods[i].on) return null
        val mods = el.mods.filterIndexed { k, m -> k <= i || m.type == EffectType.BEND }
        return d.updateElement(elId) { it.copy(mods = mods) }.copy(solo = setOf(elId))
    }

    /** Lock: rest pose (else the simulated pose with the physics handle). */
    fun setBonesLocked(on: Boolean) {
        if (on) { physJob?.cancel(); physJob = null; physTarget = null; _physShift.value = 0f to 0f; physEpoch++ }
        setBoneTool { it.copy(locked = on) }
    }

    /** A bone of [elId] picked in the Bones tab's list (also the one the Bone Editor edits). */
    fun selectBone(elId: String, boneId: String?) {
        _ui.update { u ->
            u.copy(selectedBone = boneId, boneTool = u.boneTool?.let { t -> if (t.elementId == elId) t.copy(selectedBone = boneId, weightBone = boneId ?: t.weightBone) else t })
        }
    }

    fun setBoneName(elId: String, boneId: String, name: String, live: Boolean = false) {
        val f: (AnimDoc) -> AnimDoc = { d -> d.updateElement(elId) { e -> e.copy(boneSystem = e.boneSystem.copy(bones = e.boneSystem.bones.map { if (it.id == boneId) it.copy(name = name) else it })) } }
        if (live) update(f) else edit(f)
    }

    /** The bones [ids] of [elId] named at once ([com.subspace.stickerlab.data.batchNames]). */
    fun setBoneNames(elId: String, names: Map<String, String>) = edit { d ->
        d.updateElement(elId) { e -> e.copy(boneSystem = e.boneSystem.copy(bones = e.boneSystem.bones.map { b -> names[b.id]?.let { b.copy(name = it) } ?: b })) }
    }

    fun setBoneShowName(elId: String, boneId: String, on: Boolean) = edit { d ->
        d.updateElement(elId) { e -> e.copy(boneSystem = e.boneSystem.copy(bones = e.boneSystem.bones.map { if (it.id == boneId) it.copy(showName = on) else it })) }
    }

    /** Lists bone [boneId] of [elId] in the hierarchy (or not; one with elements on it stays listed anyway). */
    /** Bone [boneId] of [elId]'s bone system made the source bone (again: flipped), see [com.subspace.stickerlab.data.BoneSystem.withSourceBone]. */
    fun setSourceBone(elId: String, boneId: String) = edit { d ->
        d.updateElement(elId) { e -> e.copy(boneSystem = e.boneSystem.withSourceBone(boneId)) }
    }

    fun setBoneInHierarchy(elId: String, boneId: String, on: Boolean) = edit { d ->
        d.updateElement(elId) { e -> e.copy(boneSystem = e.boneSystem.copy(bones = e.boneSystem.bones.map { if (it.id == boneId) it.copy(inHierarchy = on) else it })) }
    }

    /**
     * Hangs [id] on bone [boneId] of [parentId]'s bone system (it swings, moves and stretches with that
     * bone), keeping where it is on screen.
     */
    fun attachToBone(id: String, parentId: String, boneId: String) {
        if (id == AnimDoc.CAMERA_ID) return
        val d = _ui.value.doc
        if (parentId == id || d.isInside(parentId, id)) { showMessage("Can't attach an element to itself or its children"); return }
        edit { doc ->
            doc.updateElement(id) { el ->
                val e2 = el.copy(parentId = parentId, parentBone = boneId)
                e2.copy(transform = keepPlace(doc, e2, parentId))
            }.let { nd ->
                val list = nd.elements.toMutableList()
                val e = list.removeAt(list.indexOfFirst { it.id == id }); list += e
                nd.copy(elements = list)
            }
        }
        val b = d.element(parentId)?.boneSystem?.let { r -> r.bone(boneId)?.let { r.nameOf(it) } } ?: "the bone"
        showMessage("Attached to $b")
    }

    // ---- what the preview shows: the scene, an element alone, or the Bone Editor's still bone system ----

    private var pvKey: Array<Any?> = arrayOfNulls(0)
    private var pvDoc: AnimDoc? = null

    /**
     * The document the preview draws: the scene as edited; with "show alone" only the selected
     * element (and its children); in the Bone Editor the element with the bones still (its motion and its
     * parents' off), in its rest pose while locked, alone unless the scene is to be shown.
     */
    fun previewDoc(u: EditorUi): AnimDoc {
        val tool = u.boneTool
        val st = appPrefs.settings.value
        val mask = maskShown(u)
        if (tool == null && mask == null && !u.focusMode && !st.performanceMode && !st.draftPreview && u.nodeFocus == null) return u.doc
        val sel = u.selected?.id?.takeIf { it != AnimDoc.CAMERA_ID }
        val key = arrayOf<Any?>(
            u.doc, tool?.elementId, tool?.locked, tool?.mode == BoneMode.ANIMATE, st.boneShowScene, st.boneHideChildren, if (tool == null && u.focusMode) sel else null,
            st.performanceMode, if (st.performanceMode) u.openEffects else null, u.nodeFocus, st.draftPreview, mask,
        )
        synchronized(this) {
            val k0 = pvKey
            if (pvDoc != null && k0.size == key.size && k0[0] === key[0] && (1 until key.size).all { k0[it] == key[it] }) return pvDoc!!
        }
        val base = when {
            tool != null -> boneStill(u.doc, tool.elementId, tool.locked && tool.mode != BoneMode.ANIMATE, st.boneShowScene, st.boneHideChildren)
            mask != null -> maskSolo(u.doc, mask)
            nodeSolo(u.doc, u.nodeFocus) != null -> nodeSolo(u.doc, u.nodeFocus)!!
            u.focusMode && sel != null -> u.doc.copy(solo = focusShown(u))
            else -> u.doc
        }
        val full = if (st.performanceMode) com.subspace.stickerlab.data.DraftPreview.withoutHeavy(base, u.openEffects) else base
        val out = if (st.draftPreview) com.subspace.stickerlab.data.DraftPreview.of(full) else full
        synchronized(this) { pvKey = key; pvDoc = out }
        return out
    }

    /** The effects open in the Effects tab (drawn even in Performance mode). */
    fun setOpenEffects(ids: Set<String>) { if (_ui.value.openEffects != ids) _ui.update { it.copy(openEffects = ids) } }

    private fun descendants(d: AnimDoc, id: String): Set<String> = d.elements.filter { it.id != id && d.isInside(it.id, id) }.map { it.id }.toSet()

    private fun ancestors(d: AnimDoc, id: String): Set<String> {
        val out = LinkedHashSet<String>()
        var cur = d.element(id)?.parentId
        while (cur != null && out.add(cur)) cur = d.element(cur)?.parentId
        return out
    }

    /** [id] still (its motion and its parents' off), its Bones off when [locked]; alone unless [scene]; without children if [hideChildren]. */
    private fun boneStill(doc: AnimDoc, id: String, locked: Boolean, scene: Boolean, hideChildren: Boolean): AnimDoc {
        val chain = ancestors(doc, id) + id
        var d = doc.copy(elements = doc.elements.map { e ->
            if (e.id !in chain) e else e.copy(
                motion = e.motion.copy(on = false),
                mods = if (locked && e.id == id) e.mods.map { m -> if (m.type == EffectType.BEND) m.copy(on = false) else m } else e.mods,
            )
        })
        val kids = descendants(doc, id)
        if (!scene) d = d.copy(solo = setOf(id) + (if (hideChildren) emptySet() else kids))
        else if (hideChildren) d = d.copy(solo = doc.elements.map { it.id }.toSet() - kids)
        return d
    }

    // ---- live physics (Bone Editor, simulated pose): drag the handle, the bones swing --------

    private val _physShift = MutableStateFlow(0f to 0f)
    /** Where the dragged element is drawn now, relative to its place (frame units). */
    val physShift: StateFlow<Pair<Float, Float>> = _physShift.asStateFlow()
    /** The finger's offset from where the drag began (frame units); null = let go. */
    @Volatile private var physTarget: Pair<Float, Float>? = null
    private var physJob: Job? = null
    /** Counts finished physics runs: the preview draws its normal frame again after one. */
    @Volatile private var physEpoch = 0

    /** The physics handle dragged by ([dx], [dy]) frame units since it went down. */
    fun physicsDrag(dx: Float, dy: Float) {
        physTarget = dx to dy
        if (physJob?.isActive != true) startPhysics()
    }

    /** The physics handle let go: the element springs back to its place, the bones swing out. */
    fun physicsRelease() { physTarget = null }

    private fun startPhysics() {
        val u = _ui.value
        val tool = u.boneTool ?: return
        if (tool.locked) return
        val doc = previewDoc(u)
        val el = doc.element(tool.elementId) ?: return
        val m = el.mods.firstOrNull { it.on && it.type == EffectType.BEND }
        if (m == null) { showMessage("Switch the Bones effect on to try the physics"); return }
        if (el.boneSystem.tree().isEmpty()) { showMessage("Add some bones first"); return }
        val state = currentEval(doc).state(el.id) ?: return
        val world = state.world
        val size = previewSize(doc).toFloat()
        val plan = com.subspace.stickerlab.anim.BoneSkin.plan(state, size)
        val live = com.subspace.stickerlab.anim.Jiggle.Live(plan.tree, size, el.forceFields, plan.amounts, plan.like).apply { setWorld(world) }
        val limits = plan.limits(boneLimit(el) ?: -1f)
        val net = com.subspace.stickerlab.anim.GridPhysics.model(state, m, plan, size)?.let { com.subspace.stickerlab.anim.GridPhysics.Live(it, world, size) }
        val st = appPrefs.settings.value
        // the springs count in loops: one loop of the test animation in seconds
        val loopSec = (doc.output.seconds.toDouble() * st.boneFrames / st.boneSpeed.coerceAtLeast(0.05f)).coerceIn(0.2, 30.0)
        val frames = doc.output.frames.coerceAtLeast(1)
        val i = _index.value.coerceIn(0, frames - 1)
        physJob = viewModelScope.launch {
            var px = 0.0; var py = 0.0; var vx = 0.0; var vy = 0.0
            var last = System.nanoTime()
            var drawingJob: Job? = null
            try {
                while (isActive) {
                    here()
                    val now = System.nanoTime()
                    val dt = ((now - last) / 1e9).coerceIn(0.001, 0.05)
                    last = now
                    val tgt = physTarget
                    val tx = (tgt?.first ?: 0f) * size.toDouble(); val ty = (tgt?.second ?: 0f) * size.toDouble()
                    // the element follows the finger on a stiff spring (smooth accelerations), springs back when let go
                    val (w, z) = if (tgt != null) 30.0 to 0.9 else 13.0 to 0.8
                    val ax = w * w * (tx - px) - 2 * z * w * vx
                    val ay = w * w * (ty - py) - 2 * z * w * vy
                    vx += ax * dt; vy += ay * dt
                    px += vx * dt; py += vy * dt
                    live.step(dt / loopSec, ax * loopSec * loopSec, ay * loopSec * loopSec, m.p("stiffness"), m.p("spring"))
                    net?.step(dt / loopSec, ax * loopSec * loopSec, ay * loopSec * loopSec, m.p("amount"), live.angles(m.p("amount"), limits), live.stretches(m.p("amount")))
                    _physShift.value = (px / size).toFloat() to (py / size).toFloat()
                    if (drawingJob?.isActive != true) {
                        val turns = live.angles(m.p("amount"), limits); val long = live.stretches(m.p("amount"))
                        val pose = com.subspace.stickerlab.data.LivePose(el.id, net?.turned(turns) ?: turns, long, net?.now())
                        val uNow = _ui.value
                        val d2 = previewDoc(uNow).copy(livePose = pose)
                        drawingJob = launch {
                            val r = withContext(renderThread) {
                                val r = editorRenderer(previewSize(d2))
                                runCatching { synchronized(r) { r.render(previewCache, d2, i, frames, false) }.asImageBitmap() to overlayAt(d2, i, uNow, false) }.getOrNull()
                            }
                            if (r != null && physJob?.isActive == true) { _frame.value = r.first; _overlay.value = r.second }
                        }
                    }
                    val still = kotlin.math.abs(px) < 0.3 && kotlin.math.abs(py) < 0.3 && kotlin.math.abs(vx) < 4 && kotlin.math.abs(vy) < 4
                    if (tgt == null && still && !live.moving && net?.moving != true) break
                    delay(16)
                }
            } finally {
                drawingJob?.cancel()
                _physShift.value = 0f to 0f
                physEpoch++
            }
        }
    }

    // ---- split view: the element alone, animated by a test motion --------------------------

    private val _testFrame = MutableStateFlow<ImageBitmap?>(null)
    /** The split view's animated picture (Bone Editor). */
    val testFrame: StateFlow<ImageBitmap?> = _testFrame.asStateFlow()
    private val _testPlaying = MutableStateFlow(true)
    val testPlaying: StateFlow<Boolean> = _testPlaying.asStateFlow()
    fun setTestPlaying(on: Boolean) { _testPlaying.value = on }
    private var testJob: Job? = null
    private val testThread = Dispatchers.Default.limitedParallelism(1)
    private var testKey: Array<Any?> = arrayOfNulls(0)
    private var testDocV: AnimDoc? = null

    /** The split view's document: the element with the bones alone with the chosen test motion, frames and speed from the settings. */
    private fun testDoc(u: EditorUi, st: com.subspace.stickerlab.data.AppSettings): AnimDoc? {
        val tool = u.boneTool ?: return null
        val key = arrayOf<Any?>(u.doc, tool.elementId, st.boneTestMotion, st.boneFrames, st.boneHideChildren)
        val k0 = testKey
        if (testDocV != null && k0.size == key.size && k0[0] === key[0] && (1 until key.size).all { k0[it] == key[it] }) return testDocV
        val doc = u.doc
        val id = tool.elementId
        val chain = ancestors(doc, id)
        var d = if (st.boneTestMotion == "own") doc else doc.copy(elements = doc.elements.map { e ->
            when {
                e.id == id -> e.copy(motion = MotionSettings().copy(target = e.motion.target).added(st.boneTestMotion))
                e.id in chain -> e.copy(motion = e.motion.copy(on = false))
                else -> e
            }
        })
        val frames = (doc.output.frames * st.boneFrames).roundToInt().coerceIn(4, 240)
        d = d.copy(
            output = d.output.unfitted().copy(frames = frames),
            solo = setOf(id) + (if (st.boneHideChildren) emptySet() else descendants(doc, id)),
        )
        testKey = key; testDocV = d
        return d
    }

    /** Plays the split view while the Bone Editor is open (frames kept while nothing changes). */
    private fun startTestLoop() {
        testJob?.cancel()
        testJob = viewModelScope.launch {
            val r = FrameRenderer(TEST_SIZE)
            var shown: AnimDoc? = null
            var cache = arrayOfNulls<ImageBitmap>(0)
            var i = 0
            while (isActive) {
                here()
                val t0 = System.nanoTime()
                val st = appPrefs.settings.value
                val u = _ui.value
                val d = if (st.boneSplit) testDoc(u, st) else null
                if (d == null || (previews.isEmpty() && d.elements.any { it.isImage })) { delay(120); continue }
                if (d !== shown) { shown = d; cache = arrayOfNulls(d.output.frames); i = i.coerceIn(0, cache.size - 1) }
                val n = cache.size
                val img = cache[i] ?: withContext(testThread) {
                    runCatching { r.render(previewCache, d, i, n, false).asImageBitmap() }.getOrNull()
                }?.also { if (n <= MAX_TEST_FRAMES) cache[i] = it }
                if (img != null && shown === d) _testFrame.value = img
                if (_testPlaying.value) i = (i + 1) % n
                val ms = (d.output.frameMs / st.boneSpeed.coerceAtLeast(0.05f)).toLong().coerceIn(8, 2000)
                delay(max(4L, ms - (System.nanoTime() - t0) / 1_000_000))
            }
        }
    }

    // ---- painted weights -----------------------------------------------------------------

    /** Switches [elId]'s painted weights on (made from the automatic ones the first time) or off. */
    fun setWeightsOn(elId: String, on: Boolean, reset: Boolean = false) {
        val d = _ui.value.doc
        val el = d.element(elId) ?: return
        val boneSystem = el.boneSystem
        if (on && (boneSystem.weights == null || reset)) {
            if (boneSystem.bones.isEmpty()) { showMessage("Add some bones first"); return }
            val st = currentEval(previewDoc(_ui.value)).state(elId)
            val s = previewSize(d).toFloat()
            // what was shown until now (the automatic blend, cut at the gaps when that is on)
            val map = com.subspace.stickerlab.anim.BoneSkin.run {
                st?.let { shares(it.drawnAs(it.el.copy(boneSystem = boneSystem.copy(weightsOn = false))), s, parts = false) }?.map
                    ?: around(boneSystem, (st?.hw ?: s * 0.3f) / s, (st?.hh ?: s * 0.3f) / s).let { b ->
                        com.subspace.stickerlab.anim.Weights.fromAuto(boneSystem, b[0], b[1], b[2], b[3], el.mods.firstOrNull { it.type == EffectType.BEND }?.p("smooth") ?: 0.5f)
                    }
            }
            edit { dd -> dd.updateElement(elId) { it.copy(boneSystem = it.boneSystem.copy(weights = map, weightsOn = true)) } }
            if (reset) showMessage("Weights reset to the automatic ones")
        } else {
            edit { dd -> dd.updateElement(elId) { it.copy(boneSystem = it.boneSystem.copy(weightsOn = on)) } }
        }
        weightWork = null
    }

    /** Painted weights: gives the bones added since (no weight yet) their automatic share; the painted rest is kept. */
    fun weighNewBones(elId: String) {
        val el = _ui.value.doc.element(elId) ?: return
        val map = el.boneSystem.weights ?: return
        val smooth = el.mods.firstOrNull { it.type == EffectType.BEND }?.p("smooth") ?: 0.5f
        val n = com.subspace.stickerlab.anim.Weights.unweighted(map, el.boneSystem).size
        val m2 = com.subspace.stickerlab.anim.Weights.weighNewBones(map, el.boneSystem, smooth) ?: return showMessage("Every bone has weight already")
        edit { d -> d.updateElement(elId) { it.copy(boneSystem = it.boneSystem.copy(weights = m2)) } }
        weightWork = null
        showMessage(if (n == 1) "1 new bone weighted" else "$n new bones weighted")
    }

    /** The stroke of the weight brush going on, and its colors. */
    @Volatile private var weightWork: com.subspace.stickerlab.anim.WeightStroke? = null
    private var weightPaint: com.subspace.stickerlab.anim.WeightPicture? = null

    /** Weight mode: one touch event (frame 0..1) of a stroke. */
    private fun weightGesture(ev: BoneEvent, nx: Float, ny: Float, tool: BoneTool, pts: Map<String, Pair<Float, Float>>, boneSystem: BoneSystem) {
        val map = boneSystem.weights
        if (!boneSystem.weightsOn || map == null) {
            if (ev == BoneEvent.UP) showMessage("Turn on painted weights first (the button on the side)")
            return
        }
        val p = nx to ny
        when (ev) {
            BoneEvent.DOWN -> {
                boneMoved = false; boneLast = p; boneFinger = p; boneLoop = if (tool.lasso) listOf(p) else emptyList()
                weightWork = null; weightPaint = null
                return
            }
            BoneEvent.MOVE -> {
                if (!boneMoved && boneLast?.let { dist2(it, p) > (HIT * 0.3f).let { h -> h * h } } != false) boneMoved = true
                boneFinger = p
                if (!boneMoved) return
            }
            BoneEvent.UP, BoneEvent.CANCEL -> {
                boneFinger = null
                if (!boneMoved) {
                    // a tap on a bone picks it
                    val hit = boneSystem.bones.filter { !it.weightless }.mapNotNull { b ->
                        val a = pts[b.a] ?: return@mapNotNull null
                        val c = pts[b.b] ?: return@mapNotNull null
                        b.id to segDist2(p, a, c)
                    }.minByOrNull { it.second }?.takeIf { it.second < HIT * HIT }?.first
                    if (hit != null) {
                        setBoneTool { it.copy(weightBone = hit, selectedBone = hit) }
                        weightWork = null
                        return
                    }
                }
            }
        }
        if (tool.lasso) {
            if (ev == BoneEvent.MOVE) { boneLoop = boneLoop + p; return }
            val loop = boneLoop; boneLoop = emptyList()
            lassoWeights(map, boneSystem, tool, loop)
            weightWork = null
            return
        }
        val st = currentEval(previewDoc(_ui.value)).state(tool.elementId) ?: return
        val work = weightWork ?: com.subspace.stickerlab.anim.WeightStroke(map, boneSystem, strokeMask(map, boneSystem, tool)).also { weightWork = it }
        val c = work.channels.indexOf(boneSystem.carrier(tool.weightBone) ?: return).takeIf { it >= 0 } ?: return
        val (x, y) = boneLocal(p.first, p.second) ?: return
        // the brush radius in the element's own units (it may be scaled)
        val r = boneLocal(p.first + tool.radius, p.second)?.let { (ax, ay) -> kotlin.math.hypot(ax - x, ay - y) } ?: tool.radius
        val brush = com.subspace.stickerlab.anim.WeightStroke.Brush(c, tool.weightOp, r, tool.strength, tool.more, tool.target, tool.falloff)
        // it starts where the finger came down
        boneLast?.let { boneLocal(it.first, it.second) }?.let { (ax, ay) -> work.to(ax, ay, brush); boneLast = null }
        if (ev == BoneEvent.MOVE) work.to(x, y, brush) else work.end(brush)
        // the colors follow the finger at once…
        val now = android.os.SystemClock.uptimeMillis()
        if (ev == BoneEvent.MOVE) {
            showWeights(el = _ui.value.doc.element(tool.elementId) ?: return, st, work)
            // …the bent element (and the project) about 8 times a second; the end of the stroke always
            if (now - weightShown < WEIGHT_SHOW_MS) return
        }
        weightShown = now
        val m2 = work.painted()
        if (ev != BoneEvent.MOVE) { weightWork = null; weightPaint = null }
        editBones(live = ev == BoneEvent.MOVE) { it.copy(weights = m2) }
        if (ev != BoneEvent.MOVE) commit()
    }

    /** Puts the weights as painted so far on the preview, without waiting for the bent element. */
    private fun showWeights(el: Element, st: com.subspace.stickerlab.anim.ElementState, work: com.subspace.stickerlab.anim.WeightStroke) {
        val o = _overlay.value
        val r = o.boneSystem ?: return
        _overlay.value = o.copy(boneSystem = r.copy(weights = weightGhost(el, st, work.map), finger = boneFinger))
    }

    /** What of the picked area's outline is being dragged. */
    private class CurveDrag(val line: Int, val index: Int, /** 0 = the point, −1 / 1 = its handle before / after. */ val part: Int, val points: List<com.subspace.stickerlab.anim.CurvePoint>, val from: Pair<Float, Float>)
    private var curveDrag: CurveDrag? = null

    /** The outline of the picked area can be edited: one area, and no line is to be added to it or cut from it. */
    private fun curveOf(tool: BoneTool, boneSystem: BoneSystem): com.subspace.stickerlab.data.StiffPart? =
        if (tool.mode != BoneMode.PARTS || tool.multi || tool.areaDraw != AreaDraw.NEW) null else boneSystem.parts.firstOrNull { it.id == tool.part }

    /** Area mode: the picked area's outline is a Bezier curve; its points and the two handles of the selected one are dragged. True = this touch was one of them. */
    private fun curveGesture(ev: BoneEvent, p: Pair<Float, Float>, tool: BoneTool, boneSystem: BoneSystem): Boolean {
        val part = curveOf(tool, boneSystem) ?: return false
        if (ev == BoneEvent.DOWN) {
            curveDrag = null
            val marks = _overlay.value.boneSystem?.curve.orEmpty()
            val hits = marks.flatMap { m ->
                val a = m.at
                listOf(Triple(m, 0, dist2(p, a.x to a.y))) + if (!m.selected) emptyList() else listOf(Triple(m, -1, dist2(p, a.inX to a.inY)), Triple(m, 1, dist2(p, a.outX to a.outY)))
            }
            val hit = hits.minByOrNull { it.third }?.takeIf { it.third < (HIT * 0.7f).let { h -> h * h } } ?: return false
            val points = part.lines.getOrNull(hit.first.line)?.curvePoints()?.takeIf { hit.first.index in it.indices } ?: return false
            val from = boneLocal(p.first, p.second) ?: return false
            holdJob?.cancel(); boneHeld = false; boneMoved = false; boneLast = p
            curveDrag = CurveDrag(hit.first.line, hit.first.index, hit.second, points, from)
            setBoneTool { it.copy(curvePoint = hit.first.line to hit.first.index) }
            return true
        }
        val d = curveDrag ?: return false
        if (ev == BoneEvent.MOVE) {
            if (!boneMoved && boneLast?.let { dist2(it, p) > (HIT * 0.2f).let { h -> h * h } } == false) return true
            boneMoved = true
            val at = boneLocal(p.first, p.second) ?: return true
            val dx = at.first - d.from.first; val dy = at.second - d.from.second
            val c = d.points[d.index]
            // (by the finger's way: nothing jumps when it is touched beside its middle)
            val now = when (d.part) { 0 -> c.movedTo(c.x + dx, c.y + dy); 1 -> c.withHandle(true, c.outX + dx, c.outY + dy); else -> c.withHandle(false, c.inX + dx, c.inY + dy) }
            val points = d.points.toMutableList().also { it[d.index] = now }
            editBones(live = true) { r -> r.copy(parts = r.parts.map { a -> if (a.id != part.id) a else a.copy(lines = a.lines.mapIndexed { i, l -> if (i == d.line) l.along(points) else l }) }) }
        } else { curveDrag = null; if (boneMoved) commit() }
        return true
    }

    /** Area mode: a line drawn around a part marks it stiff; a tap picks a marked one. */
    private fun partGesture(ev: BoneEvent, p: Pair<Float, Float>, tool: BoneTool, boneSystem: BoneSystem) {
        if (curveGesture(ev, p, tool, boneSystem)) return
        when (ev) {
            BoneEvent.DOWN -> {
                boneMoved = false; boneLast = p; boneFinger = p; boneLoop = listOf(p)
                holdJob?.cancel()
                val hit = if (tool.multi) null else boneLocal(p.first, p.second)?.let { (x, y) -> boneSystem.parts.lastOrNull { it.holds(x, y) }?.id }
                if (hit != null) watchHold { it.copy(pickedParts = it.pickedParts + hit) }
            }
            BoneEvent.MOVE -> {
                if (boneHeld) return
                boneFinger = p
                if (boneLast?.let { dist2(it, p) > (HIT * 0.3f).let { h -> h * h } } != false) boneMoved = true
                // (points close together add nothing)
                if (boneLoop.lastOrNull()?.let { dist2(it, p) >= 0.006f * 0.006f } == true) boneLoop = boneLoop + p
            }
            BoneEvent.UP, BoneEvent.CANCEL -> {
                val loop = boneLoop; boneLoop = emptyList(); boneFinger = null
                if (wasHeld()) return
                if (!boneMoved) {
                    val (x, y) = boneLocal(p.first, p.second) ?: return
                    val hit = boneSystem.parts.lastOrNull { it.holds(x, y) }?.id
                    setBoneTool { it.tapPart(hit) }
                    return
                }
                if (loop.size < 3) return
                if (boneSystem.bones.isEmpty()) return showMessage("Add some bones first")
                // at most 64 points: as fine as the weights are
                val step = if (closingLasso) 1 else max(1, ceil(loop.size / 64f).toInt())
                val line = loop.filterIndexed { i, _ -> i % step == 0 }.map { boneLocal(it.first, it.second) ?: return }
                val drawn = com.subspace.stickerlab.data.AreaLine(line.flatMap { listOf(it.first, it.second) }, tool.areaDraw != AreaDraw.REMOVE)
                    // (a Bezier curve from the start: what is seen does not jump when it is edited)
                    .let { l -> l.along(if (closingLasso) com.subspace.stickerlab.anim.AreaCurve.straight(line) else l.curvePoints()) }
                val picked = boneSystem.parts.filter { it.id in tool.parts }
                when {
                    tool.areaDraw == AreaDraw.REMOVE && picked.isEmpty() -> showMessage("Pick an area first")
                    // (nothing picked to add to: a new one)
                    tool.areaDraw == AreaDraw.NEW || picked.isEmpty() -> {
                        // the lowest number free: names and colors stay when others go
                        val slot = generateSequence(0) { it + 1 }.first { n -> boneSystem.parts.none { it.slot == n } }
                        val part = tool.nextPart.copy(id = Ids.new("sp"), lines = listOf(drawn), slot = slot)
                        editBones { it.copy(parts = it.parts + part) }
                        setBoneTool { it.tapPart(part.id) }
                    }
                    else -> {
                        // cut away whole: it is gone (looked at in a grid over what is left)
                        fun empty(next: com.subspace.stickerlab.data.StiffPart): Boolean {
                            val pts = next.lines.filter { it.add }.flatMap { it.points }
                            val x0 = pts.minOf { it.first }; val x1 = pts.maxOf { it.first }; val y0 = pts.minOf { it.second }; val y1 = pts.maxOf { it.second }
                            return (0 until 48 * 48).none { k -> next.holds(x0 + (x1 - x0) * (k % 48 + 0.5f) / 48, y0 + (y1 - y0) * (k / 48 + 0.5f) / 48) }
                        }
                        val next = picked.map { it.copy(lines = it.lines + drawn) }.associateBy { it.id }
                        val gone = next.values.filter { empty(it) }.map { it.id }.toSet()
                        editBones { r -> r.copy(parts = r.parts.filter { it.id !in gone }.map { next[it.id] ?: it }) }
                        dropParts(gone)
                    }
                }
            }
        }
    }

    /** Cuts mode: a line drawn over the picture cuts it there; a tap picks a cut. */
    private fun cutGesture(ev: BoneEvent, p: Pair<Float, Float>, tool: BoneTool, boneSystem: BoneSystem) {
        when (ev) {
            BoneEvent.DOWN -> { boneMoved = false; boneLast = p; boneLoop = listOf(p) }
            BoneEvent.MOVE -> {
                if (boneLast?.let { dist2(it, p) > (HIT * 0.3f).let { h -> h * h } } != false) boneMoved = true
                if (tool.straightCut) boneLoop = boneLoop.take(1) + p
                else if (boneLoop.lastOrNull()?.let { dist2(it, p) >= 0.006f * 0.006f } == true) boneLoop = boneLoop + p
            }
            BoneEvent.UP, BoneEvent.CANCEL -> {
                val drawn = boneLoop; boneLoop = emptyList(); boneFinger = null
                if (!boneMoved) {
                    val hit = _overlay.value.boneSystem?.cuts?.mapIndexed { i, (l, _) -> i to (l.zipWithNext().minOfOrNull { (a, b) -> segDist2(p, a, b) } ?: Float.MAX_VALUE) }
                        ?.minByOrNull { it.second }?.takeIf { it.second < HIT * HIT * 0.5f }?.let { boneSystem.cuts.getOrNull(it.first)?.id }
                    setBoneTool { it.copy(selectedCut = hit) }
                    return
                }
                if (drawn.size < 2) return
                if (boneSystem.bones.isEmpty()) return showMessage("Add some bones first")
                // at most 64 points: finer than the mesh cut by it
                val step = max(1, ceil(drawn.size / 64f).toInt())
                val line = drawn.filterIndexed { i, _ -> i % step == 0 || i == drawn.lastIndex }.map { boneLocal(it.first, it.second) ?: return }
                // drawn around something: closed
                val long = drawn.zipWithNext().sumOf { (a, b) -> kotlin.math.sqrt(dist2(a, b)).toDouble() }
                val round = line.size > 3 && dist2(drawn.first(), drawn.last()) < HIT * HIT && long > 4 * HIT
                val cut = com.subspace.stickerlab.data.CutLine(Ids.new("cut"), (if (round) line + line.first() else line).flatMap { listOf(it.first, it.second) })
                // painted weights: the bones let go of what is behind it now
                val map = boneSystem.weights?.takeIf { boneSystem.weightsOn }?.let { m ->
                    val w = com.subspace.stickerlab.anim.Weights
                    val (f, channels) = w.withAllBones(w.decode(m).copyOf(), m.res, m.channels, boneSystem)
                    com.subspace.stickerlab.anim.WeightGaps.cut(m, f, channels, boneSystem, com.subspace.stickerlab.anim.Walls.into(null, listOf(cut), floatArrayOf(m.x0, m.y0, m.x1, m.y1))!!)
                    w.with(m, f, channels)
                }
                weightWork = null
                editBones { it.copy(cuts = it.cuts + cut, weights = map ?: it.weights) }
                setBoneTool { it.copy(selectedCut = cut.id) }
            }
        }
    }

    /** Cuts mode: cut [id] heals (null = all of them). */
    fun deleteBoneCut(id: String?) {
        editBones { r -> r.copy(cuts = if (id == null) emptyList() else r.cuts.filter { it.id != id }) }
        setBoneTool { it.copy(selectedCut = it.selectedCut.takeIf { c -> id != null && c != id }) }
    }

    /** Area mode: changes the picked areas ([live] = a slider being dragged, [commit] when let go); none picked: the ones drawn next. */
    fun bonePart(live: Boolean = true, f: (com.subspace.stickerlab.data.StiffPart) -> com.subspace.stickerlab.data.StiffPart) {
        val ids = _ui.value.boneTool?.parts.orEmpty()
        if (ids.isEmpty()) setBoneTool { it.copy(nextPart = f(it.nextPart)) }
        else editBones(live = live) { r -> r.copy(parts = r.parts.map { if (it.id in ids) f(it) else it }) }
    }

    /** Area mode: area [id] is soft again. */
    fun deleteBonePart(id: String) = deleteBoneParts(setOf(id))

    /** Area mode: areas [ids] go, in one step. */
    fun deleteBoneParts(ids: Set<String>) {
        editBones { r -> r.copy(parts = r.parts.filter { it.id !in ids }) }
        dropParts(ids)
    }

    private fun dropParts(ids: Set<String>) = setBoneTool { it.copy(selectedPart = it.selectedPart.takeIf { p -> p !in ids }, pickedParts = it.pickedParts - ids) }

    /** Whether the bones let go of parts across a transparent gap (the Bones effect's "Cut at gaps"). */
    fun setBoneGaps(elId: String, on: Boolean) =
        edit { d -> d.updateElement(elId) { e -> e.copy(mods = e.mods.map { if (it.type == EffectType.BEND) it.copy(params = it.params + ("gaps" to if (on) 1f else 0f)) else it }) } }

    /** Grid physics: [key] of the Bones settings of [elId] at [v]; [live] = while a slider is dragged. */
    fun setGrid(elId: String, key: String, v: Float, live: Boolean = false) {
        val f: (AnimDoc) -> AnimDoc = { d -> d.updateElement(elId) { e -> e.copy(mods = e.mods.map { if (it.type == EffectType.BEND) it.copy(params = it.params + (key to v)) else it }) } }
        if (live) update(f) else edit(f)
    }

    /** A lasso ([loop], frame 0..1) around a part of the picture: its weights as [BoneTool.lassoOp] says. */
    private fun lassoWeights(old: com.subspace.stickerlab.data.WeightMap, boneSystem: BoneSystem, tool: BoneTool, loop: List<Pair<Float, Float>>) {
        if (loop.size < 3) return
        val line = loop.map { boneLocal(it.first, it.second) ?: return }
        val w = com.subspace.stickerlab.anim.Weights
        // (on the brush's finer grid)
        val fine = com.subspace.stickerlab.anim.WeightStroke(old, boneSystem, null)
        val map = fine.map; val f = fine.f; val channels = fine.channels
        val bone = boneSystem.carrier(tool.weightBone) ?: return
        val c = channels.indexOf(bone).takeIf { it >= 0 } ?: return
        val soft = if (tool.lassoOp != com.subspace.stickerlab.anim.LassoOp.SOFT) null else {
            val smooth = _ui.value.doc.element(tool.elementId)?.mods?.firstOrNull { it.type == EffectType.BEND }?.p("smooth") ?: 0.5f
            val auto = w.fromAuto(boneSystem, map.x0, map.y0, map.x1, map.y1, smooth, map.res)
            val af = w.decode(auto); val ac = auto.channels.size
            val at = channels.map { auto.channels.indexOf(it) }
            FloatArray(f.size) { i -> at[i % channels.size].let { a -> if (a < 0) 0f else af[i / channels.size * ac + a] } }
        }
        val mask = strokeMask(map, boneSystem, tool)
        if (!com.subspace.stickerlab.anim.WeightGaps.lasso(map, f, channels.size, listOf(line to true), tool.lassoOp, c, tool.lassoAmount, soft, mask)) { showMessage("No picture inside the lasso"); return }
        editBones { it.copy(weights = w.with(map, f, channels)) }
    }

    /** Weight mode: every bone lets go of the parts it only reaches across a transparent gap. */
    fun cutWeightsAtGaps() {
        val tool = _ui.value.boneTool ?: return
        val boneSystem = _ui.value.doc.element(tool.elementId)?.boneSystem ?: return
        val map = boneSystem.weights ?: return
        val mask = strokeMask(map, boneSystem, tool.copy(visibleOnly = true)) ?: return showMessage("No picture to look at")
        val w = com.subspace.stickerlab.anim.Weights
        viewModelScope.launch {
            val m2 = withContext(Dispatchers.Default) {
                val (f, channels) = w.withAllBones(w.decode(map).copyOf(), map.res, map.channels, boneSystem)
                com.subspace.stickerlab.anim.WeightGaps.cut(map, f, channels, boneSystem, mask)
                w.with(map, f, channels)
            }
            // (painted on meanwhile: not over that)
            if (_ui.value.doc.element(tool.elementId)?.boneSystem?.weights !== map) return@launch
            edit { d -> d.updateElement(tool.elementId) { it.copy(boneSystem = it.boneSystem.copy(weights = m2)) } }
            weightWork = null
            showMessage("Weights cut at the gaps")
        }
    }

    /** Where the picture is over [map]'s box; null = no picture to look at (all counts). */
    private fun pictureMask(map: com.subspace.stickerlab.data.WeightMap, tool: BoneTool): com.subspace.stickerlab.anim.PictureMask? {
        val st = currentEval(previewDoc(_ui.value)).state(tool.elementId) ?: return null
        val alpha = weightMask(map, st, st.picture?.bitmap?.takeIf { !it.isRecycled }, previewSize().toFloat()) ?: return null
        pictureMaskCache?.takeIf { it.first === alpha && it.second == tool.cutAt }?.let { return it.third }
        return com.subspace.stickerlab.anim.PictureMask(WEIGHT_IMG, alpha, tool.cutAt).takeIf { !it.empty }.also { pictureMaskCache = Triple(alpha, tool.cutAt, it) }
    }
    /** What the weight brush stops at: transparent places when that is on, the cuts always; null = nothing. */
    private fun strokeMask(map: com.subspace.stickerlab.data.WeightMap, boneSystem: BoneSystem, tool: BoneTool) = com.subspace.stickerlab.anim.Walls.into(
        if (tool.visibleOnly) pictureMask(map, tool) else null, boneSystem.cuts, floatArrayOf(map.x0, map.y0, map.x1, map.y1),
    )
    private var pictureMaskCache: Triple<ByteArray, Float, com.subspace.stickerlab.anim.PictureMask?>? = null

    private var weightPaintLast: android.graphics.Bitmap? = null

    /** When a weight stroke was last shown (uptime ms), for [WEIGHT_SHOW_MS]. */
    private var weightShown = 0L

    /** The weights as a colored picture over the element (Weight mode), masked by its picture. */
    private var weightImg: Triple<Any, Any?, androidx.compose.ui.graphics.ImageBitmap>? = null
    private var weightImgKey: Any? = null

    /**
     * The picture's alpha over the weights overlay's pixels ([WEIGHT_IMG]²), null = no picture. Kept
     * while the picture, its placement and the map's bounds stay (painting changes only the shares).
     */
    private var weightMaskCache: Pair<List<Any?>, ByteArray?>? = null

    private fun weightMask(map: com.subspace.stickerlab.data.WeightMap, st: com.subspace.stickerlab.anim.ElementState, pic: android.graphics.Bitmap?, s: Float): ByteArray? {
        if (pic == null) return null
        val mv = com.subspace.stickerlab.anim.BoneSkin.toPicture(st, s) ?: return null
        val key = listOf(pic, mv.toList(), map.x0, map.y0, map.x1, map.y1)
        weightMaskCache?.takeIf { it.first == key }?.let { return it.second }
        val n = WEIGHT_IMG
        val w = pic.width; val h = pic.height
        // all the picture's pixels at once (not one call per pixel)
        val px = IntArray(w * h).also { pic.getPixels(it, 0, w, 0, 0, w, h) }
        val out = com.subspace.stickerlab.anim.PictureMask.sample(px, w, h, mv, floatArrayOf(map.x0, map.y0, map.x1, map.y1), n)
        weightMaskCache = key to out
        return out
    }

    private fun weightGhost(el: Element, st: com.subspace.stickerlab.anim.ElementState?, map: com.subspace.stickerlab.data.WeightMap?, painting: Boolean = true): BoneGhost? {
        if (map == null) return null
        if (st == null) return null
        val s = previewSize().toFloat()
        val pic = st.picture?.bitmap?.takeIf { !it.isRecycled }
        val tool = _ui.value.boneTool
        val boneColors = !painting || tool?.boneColors != false
        val heatBone = el.boneSystem.carrier(tool?.weightBone) ?: ""
        // what counts as picture is what is colored
        val least = if (painting && tool?.visibleOnly == true) pictureMask(map, tool)?.least ?: 8 else 8
        fun picture(res: Int, channels: List<String>) = com.subspace.stickerlab.anim.WeightPicture(
            res, channels, el.boneSystem, if (boneColors) null else channels.indexOf(heatBone), weightMask(map, st, pic, s), least, WEIGHT_IMG,
        )
        val stroke = weightWork?.takeIf { painting }
        val img = if (stroke != null) synchronized(stroke) {
            // while painting: only the cells changed since the last one
            val paint = weightPaint
            val d = stroke.changed()
            when {
                paint == null -> { picture(stroke.map.res, stroke.channels).also { weightPaint = it }.draw(stroke.f) }
                d == null -> weightPaintLast
                else -> paint.draw(stroke.f, d[0], d[1], d[2], d[3])
            }?.also { weightPaintLast = it }?.asImageBitmap() ?: return null
        } else {
            val key = listOf(if (boneColors) true else heatBone, least, el.boneSystem.bones.map { it.id })
            weightImg?.takeIf { it.first === map && it.second === pic && weightImgKey == key }?.third
                ?: picture(map.res, map.channels).draw(com.subspace.stickerlab.anim.Weights.decode(map)).asImageBitmap()
                    .also { weightImg = Triple(map, pic, it); weightImgKey = key }
        }
        val m = android.graphics.Matrix().apply {
            setScale((map.x1 - map.x0) * s / WEIGHT_IMG, (map.y1 - map.y0) * s / WEIGHT_IMG)
            postTranslate(map.x0 * s, map.y0 * s)
            postConcat(st.world)
            postScale(1f / s, 1f / s)
        }
        return BoneGhost(img, FloatArray(9).also { m.getValues(it) })
    }


    /** Changes the picked bones ([live] while a slider is dragged; commit at the end). */
    fun editOneBone(live: Boolean = true, f: (Bone) -> Bone) {
        val ids = _ui.value.boneTool?.bones?.ifEmpty { null } ?: return
        editBones(live) { r -> r.copy(bones = r.bones.map { if (it.id in ids) f(it) else it }) }
    }

    /** The bones as they were when a Tune slider was touched: what is spread is worked out from there, not from step to step. */
    private var tuneFrom: BoneSystem? = null
    /** Tune: [channel] of the picked bones at [v] while its slider is dragged; [tuneDone] when it is let go. */
    fun tuneBones(channel: BrushChannel, v: Float) = tuneBones { base, tool, ids -> tuned(base, ids, tool.bone, channel, v, tool.spread, tool.spreadReach) }

    /** The same for what they add to the Grid physics. */
    fun tuneBones(of: BoneGrid, v: Float) = tuneBones { base, tool, ids -> tuned(base, ids, tool.bone, v, tool.spread, -1f..1f, of.get, tool.spreadReach, of.set) }

    private fun tuneBones(f: (BoneSystem, BoneTool, Set<String>) -> BoneSystem) {
        val tool = _ui.value.boneTool ?: return
        val ids = tool.bones.ifEmpty { null } ?: return
        val base = tuneFrom ?: _ui.value.doc.element(tool.elementId)?.boneSystem?.also { tuneFrom = it } ?: return
        val next = f(base, tool, ids)
        editBones(live = true) { it.copy(bones = next.bones) }
    }
    fun tuneDone() { tuneFrom = null; commit() }

    /** The bones [ids] of [elId] carry nothing of the picture (they only join others), or do again. */
    fun setWeightless(elId: String, ids: Set<String>, on: Boolean) {
        if (ids.isEmpty()) return
        edit { d -> d.updateElement(elId) { it.copy(boneSystem = com.subspace.stickerlab.anim.Weights.weightless(it.boneSystem, ids, on)) } }
        weightWork = null
    }

    /** Deletes the picked bones. */
    fun deleteBone() {
        val ids = _ui.value.boneTool?.bones?.ifEmpty { null } ?: return
        editBones { r -> r.copy(bones = r.bones.filter { it.id !in ids }) }
        setBoneTool { it.copy(selectedBone = null, pickedBones = emptySet()) }
    }

    /** Removes every bone of the selected joint (the joint stays). */
    fun unlinkJoint() {
        val j = _ui.value.boneTool?.selectedJoint ?: return
        editBones { r -> r.copy(bones = r.bones.filter { it.a != j && it.b != j }) }
    }

    /** Joins joints [a] and [b] by a new bone (not twice, not to itself). */
    fun boneConnect(a: String, b: String) {
        if (a == b) return
        val boneSystem = _ui.value.doc.element(_ui.value.boneTool?.elementId)?.boneSystem ?: return
        if (boneSystem.joint(a) == null || boneSystem.joint(b) == null) return
        if (boneSystem.bones.any { (it.a == a && it.b == b) || (it.a == b && it.b == a) }) return
        val bone = Bone(Ids.new("bn"), a, b)
        editBones { r -> r.copy(bones = r.bones + bone) }
        setBoneTool { it.copy(selectedJoint = b, selectedBone = bone.id) }
    }

    fun setBoneTool(f: (BoneTool) -> BoneTool) = _ui.update { u -> u.copy(boneTool = u.boneTool?.let { was ->
        val now = f(was)
        // (another tool: the corners set so far belong to nothing)
        if (now.lassoPoints.isNotEmpty() && (now.mode != was.mode || !now.setsPoints(true))) now.copy(lassoPoints = emptyList()) else now
    }) }

    private fun editBones(live: Boolean = false, f: (BoneSystem) -> BoneSystem) {
        val id = _ui.value.boneTool?.elementId ?: return
        val g: (AnimDoc) -> AnimDoc = { d -> d.updateElement(id) { it.copy(boneSystem = f(it.boneSystem)) } }
        if (live) update(g) else edit(g)
    }

    /** Frame point (0..1) in the element with the bones's local space (frame units) at the shown frame. */
    private fun boneLocal(nx: Float, ny: Float): Pair<Float, Float>? {
        val d = previewDoc(_ui.value)
        val size = previewSize(d).toFloat()
        val id = _ui.value.boneTool?.elementId ?: return null
        val w = currentEval(d).state(id)?.world ?: return null
        val l = MatrixMath.map(MatrixMath.inverse(w), nx * size, ny * size)
        return l.x / size to l.y / size
    }

    /** Joints of the element with the bones in the frame (0..1) at the shown frame, and its bone system. */
    private fun boneWorld(): Pair<Map<String, Pair<Float, Float>>, BoneSystem>? {
        val d = previewDoc(_ui.value)
        val el = d.element(_ui.value.boneTool?.elementId) ?: return null
        val ev = currentEval(d).also { it.quick = true }
        val size = previewSize(d).toFloat()
        val w = ev.state(el.id)?.world ?: return null
        // where they are drawn: swung by the Bend / Jiggle as at this frame
        val pose = ev.boneNow(el.id)
        val pts = el.boneSystem.joints.associate { j ->
            val p = pose?.joint(j.id, j.x * size, j.y * size) ?: android.graphics.PointF(j.x * size, j.y * size)
            j.id to MatrixMath.map(w, p.x, p.y).let { it.x / size to it.y / size }
        }
        return pts to el.boneSystem
    }

    /** Joint drag: undoes the swing of the bone carrying the dragged joint (as it was when the drag began). */
    private var boneDragUnpose: android.graphics.Matrix? = null
    /** The finger went down beside the joint, not on it ([JOINT_ROOM]): not known yet whether it is dragged. */
    private var jointLoose = false
    /** Joint drag: where the joint was and where the finger went down (unposed local frame units). */
    private var boneDragFrom: Pair<Pair<Float, Float>, Pair<Float, Float>>? = null

    /** Local point (frame units, rest pose) under frame point ([nx], [ny]) for a joint drag. */
    private fun boneDragLocal(nx: Float, ny: Float): Pair<Float, Float>? {
        val size = previewSize().toFloat()
        val (x0, y0) = boneLocal(nx, ny) ?: return null
        return boneDragUnpose?.let { MatrixMath.map(it, x0 * size, y0 * size).let { p -> p.x / size to p.y / size } } ?: (x0 to y0)
    }

    /** A joint dropped from the joint box at frame point ([nx], [ny]): joined to the selected joint by a bone, then selected. */
    fun addJointAt(nx: Float, ny: Float) {
        val tool = _ui.value.boneTool ?: return
        val (x, y) = boneLocal(nx, ny) ?: return
        val j = Joint(Ids.new("jt"), x, y)
        val from = tool.selectedJoint?.takeIf { id -> _ui.value.doc.element(tool.elementId)?.boneSystem?.joint(id) != null }
        editBones { r -> r.copy(joints = r.joints + j, bones = if (from != null) r.bones + Bone(Ids.new("bn"), from, j.id) else r.bones) }
        setBoneTool { it.copy(selectedJoint = j.id) }
    }

    /** Deletes joint [id] (default: the selected one) with its bones; a joint it was joined to gets selected. */
    fun deleteJoint(id: String? = null) {
        val tool = _ui.value.boneTool ?: return
        val jid = id ?: tool.selectedJoint ?: return
        val boneSystem = _ui.value.doc.element(tool.elementId)?.boneSystem ?: return
        val neighbour = boneSystem.bones.firstOrNull { it.a == jid || it.b == jid }?.let { if (it.a == jid) it.b else it.a }
        editBones { it.withoutJoint(jid) }
        setBoneTool { it.copy(selectedJoint = neighbour ?: boneSystem.joints.lastOrNull { j -> j.id != jid }?.id) }
    }

    /** Reassigns [id] as the main (root) joint and reorients connected bones outward from it. */
    fun setMainJoint(id: String) {
        editBones { bs ->
            val root = bs.joints.firstOrNull { it.id == id } ?: return@editBones bs
            val newJoints = listOf(root) + bs.joints.filter { it.id != id }
            val seen = HashSet<String>().apply { add(id) }
            val queue = ArrayDeque<String>().apply { add(id) }
            val flipped = HashMap<String, Boolean>()
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                for (b in bs.bones) {
                    if (b.a == cur && seen.add(b.b)) {
                        flipped[b.id] = false; queue.add(b.b)
                    } else if (b.b == cur && seen.add(b.a)) {
                        flipped[b.id] = true; queue.add(b.a)
                    }
                }
            }
            val newBones = bs.bones.map { b -> if (flipped[b.id] == true) b.copy(a = b.b, b = b.a) else b }
            bs.copy(joints = newJoints, bones = newBones)
        }
    }

    /** Is a joint being dragged (Move tool)? */
    val boneDragging: Boolean get() = dragJoint != null

    /** The joint being dragged was dropped on the trash. */
    fun boneDropOnTrash() {
        val id = dragJoint ?: return
        dragJoint = null; boneFinger = null
        deleteJoint(id)
    }

    /** A touch on the preview while the bone tool is open ([nx], [ny] = frame 0..1). */
    /** What the touch going on found when it came down. */
    private class BoneBefore(val elId: String, val boneSystem: BoneSystem, val tool: BoneTool, val bone: String?, val marks: BoneMarks?)
    private var boneBefore: BoneBefore? = null

    /** The touch going on was the first finger of a pan or pinch: everything as it was before it, no undo step. */
    private fun boneTakeBack() {
        wasHeld()
        boneMoved = true; boneLinkFrom = null; bonePendingTap = false; boneLoop = emptyList(); boneLast = null; boneFinger = null
        dragJoint = null; boneDragFrom = null; curveDrag = null; cornerDrag = null; tuneFrom = null; animGrab = null; weightWork = null; weightPaint = null
        val was = boneBefore ?: return
        boneBefore = null
        if (_ui.value.doc.element(was.elId)?.boneSystem != was.boneSystem) update { d -> d.updateElement(was.elId) { it.copy(boneSystem = was.boneSystem) } }
        // (also what a finger that rested a while before the second one came has picked)
        _ui.update { it.copy(boneTool = was.tool, selectedBone = was.bone) }
        _overlay.value = _overlay.value.copy(boneSystem = was.marks)
    }

    /** A corner of the lasso under the finger: which one, by how much the finger is beside it, and whether it was set just now. */
    private class CornerDrag(val index: Int, val dx: Float, val dy: Float, val fresh: Boolean)
    private var cornerDrag: CornerDrag? = null
    private var closingLasso = false

    /** A lasso with set corners: a touch sets one (it goes where the finger is let go) or moves one; a tap on the first closes the line. */
    private fun cornerGesture(ev: BoneEvent, p: Pair<Float, Float>, tool: BoneTool, boneSystem: BoneSystem) {
        val set = tool.lassoPoints
        when (ev) {
            BoneEvent.DOWN -> {
                boneMoved = false; boneLast = p; cornerDrag = null; holdJob?.cancel(); boneHeld = false
                if (tool.mode == BoneMode.PARTS && boneSystem.bones.isEmpty()) return showMessage("Add some bones first")
                val at = set.indices.minByOrNull { dist2(set[it], p) }?.takeIf { dist2(set[it], p) < (HIT * 0.7f).let { h -> h * h } }
                cornerDrag = if (at != null) CornerDrag(at, set[at].first - p.first, set[at].second - p.second, false) else CornerDrag(set.size, 0f, 0f, true)
                if (at == null) setBoneTool { it.copy(lassoPoints = it.lassoPoints + p) }
            }
            BoneEvent.MOVE -> {
                if (boneLast?.let { dist2(it, p) > (HIT * 0.3f).let { h -> h * h } } != false) boneMoved = true
                val d = cornerDrag ?: return
                if (boneMoved || d.fresh) setBoneTool { t -> t.copy(lassoPoints = t.lassoPoints.mapIndexed { i, q -> if (i == d.index) p.first + d.dx to p.second + d.dy else q }) }
            }
            else -> {
                val d = cornerDrag ?: return
                cornerDrag = null
                if (!d.fresh && !boneMoved && d.index == 0) closeLasso()
            }
        }
    }

    /** The picked area's outline: the point touched last ([all] = every one) becomes a sharp corner, or round. */
    fun setCurveSharp(sharp: Boolean, all: Boolean = false) {
        val tool = _ui.value.boneTool ?: return
        val part = _ui.value.doc.element(tool.elementId)?.boneSystem?.let { curveOf(tool, it) } ?: return
        val (line, index) = tool.curvePoint
        editBones { r -> r.copy(parts = r.parts.map { a ->
            if (a.id != part.id) a else a.copy(lines = a.lines.mapIndexed { li, l ->
                val points = l.curvePoints()
                if (!all && li != line) l else l.along(points.mapIndexed { i, c -> if ((all || i == index) && c.smooth == sharp) com.subspace.stickerlab.anim.AreaCurve.turned(points, i, sharp) else c })
            })
        }) }
    }

    /** The last corner set is taken back. */
    fun undoLassoPoint() = setBoneTool { it.copy(lassoPoints = it.lassoPoints.dropLast(1)) }

    /** The line around the corners set is closed: it does what one drawn by hand does. */
    fun closeLasso() {
        val corners = _ui.value.boneTool?.lassoPoints?.takeIf { it.size >= 3 } ?: return
        setBoneTool { it.copy(lassoPoints = emptyList()) }
        curveDrag = null; boneMoved = true; boneLoop = corners; closingLasso = true
        try { boneGesture(BoneEvent.UP, corners.last().first, corners.last().second) } finally { closingLasso = false }
    }

    fun boneGesture(ev: BoneEvent, nx: Float, ny: Float) {
        if (ev == BoneEvent.CANCEL) return boneTakeBack()
        if (ev == BoneEvent.DOWN) boneBefore = _ui.value.let { u -> u.boneTool?.let { t -> u.doc.element(t.elementId)?.let { BoneBefore(it.id, it.boneSystem, t, u.selectedBone, _overlay.value.boneSystem) } } }
        val tool = _ui.value.boneTool ?: return
        val (pts, boneSystem) = boneWorld() ?: return
        val p = nx to ny
        if (!closingLasso && tool.setsPoints(boneSystem.weightsOn && boneSystem.weights != null)) {
            // (the picked area's outline can be edited as long as no new one is begun)
            if (tool.lassoPoints.isEmpty() && curveGesture(ev, p, tool, boneSystem)) return
            return cornerGesture(ev, p, tool, boneSystem)
        }
        fun jointAt(): String? = pts.minByOrNull { dist2(it.value, p) }?.takeIf { dist2(it.value, p) < HIT * HIT }?.key
        when (tool.mode) {
            BoneMode.CUT -> if (tool.connect) {
                // drag from one joint to another, or tap one and then the other
                when (ev) {
                    BoneEvent.DOWN -> { boneLinkFrom = jointAt(); boneFinger = p; boneMoved = false }
                    BoneEvent.MOVE -> { boneFinger = p; boneMoved = true }
                    BoneEvent.UP, BoneEvent.CANCEL -> {
                        val from = boneLinkFrom
                        val to = jointAt()
                        boneLinkFrom = null; boneFinger = null
                        when {
                            from != null && to != null && from != to -> boneConnect(from, to)
                            to != null && from == to -> {
                                val waiting = tool.selectedJoint
                                if (waiting != null && waiting != to && tool.connect && bonePendingTap) { boneConnect(waiting, to); bonePendingTap = false }
                                else { setBoneTool { it.copy(selectedJoint = to) }; bonePendingTap = true }
                            }
                            else -> { bonePendingTap = false; setBoneTool { it.copy(selectedJoint = null) } }
                        }
                    }
                }
                return
            }
            BoneMode.WEIGHT -> { weightGesture(ev, nx, ny, tool, pts, boneSystem); return }
            BoneMode.ANIMATE -> { animGesture(ev, nx, ny, tool, pts, boneSystem); return }
            BoneMode.PARTS -> { partGesture(ev, p, tool, boneSystem); return }
            BoneMode.SPLIT -> { cutGesture(ev, p, tool, boneSystem); return }
            BoneMode.WIRE, BoneMode.BONES -> if (tool.picksBones) {
                if (tool.pickLasso) return pickGesture(ev, p, tool, pts, boneSystem)
                when (ev) {
                    BoneEvent.DOWN -> {
                        boneMoved = false; boneLast = p; holdJob?.cancel()
                        boneHeld = false
                        boneAt(p, pts, boneSystem)?.let { id -> watchHold { it.copy(pickedBones = it.pickedBones + id) } }
                    }
                    BoneEvent.MOVE -> if (boneHeld) sweepBones(p, pts, boneSystem)
                    else if (boneLast?.let { dist2(it, p) > (HIT * 0.3f).let { h -> h * h } } != false) boneMoved = true
                    // (several: a pinch or a slip changes nothing)
                    else -> if (!wasHeld() && !(tool.multi && boneMoved)) setBoneTool { it.tapBone(boneAt(p, pts, boneSystem)) }
                }
                return
            }
            else -> {}
        }
        when (tool.mode) {
            BoneMode.BONES -> when (ev) {
                BoneEvent.DOWN -> {
                    boneMoved = false
                    boneLast = p
                    val near = pts.minByOrNull { (_, q) -> dist2(q, p) }
                    val hit = near?.takeIf { dist2(it.value, p) < HIT * HIT }?.key
                    dragJoint = hit
                    boneDragUnpose = hit?.let { id -> currentEval(previewDoc(_ui.value)).also { it.quick = true }.boneNow(tool.elementId)?.carrying(id)?.let { MatrixMath.inverse(it) } }
                    // (beside it: only once it is dragged, a tap there makes a new joint)
                    jointLoose = near != null && dist2(near.value, p) >= JOINT_ROOM * JOINT_ROOM
                    if (hit != null && !jointLoose) setBoneTool { it.copy(selectedJoint = hit) }
                    // resting on a bone (not on a joint): bones are picked from then on
                    holdJob?.cancel(); boneHeld = false
                    if (hit == null) boneAt(p, pts, boneSystem)?.let { id -> watchHold { it.copy(pickedBones = it.pickedBones + id) } }
                    // the joint moves by a share of the finger's way (fine placing), from where it is
                    boneDragFrom = hit?.let { id ->
                        val j = _ui.value.doc.element(tool.elementId)?.boneSystem?.joint(id)
                        val f = boneDragLocal(nx, ny)
                        if (j != null && f != null) (j.x to j.y) to f else null
                    }
                }
                BoneEvent.MOVE -> {
                    // more than a little way from where it went down: not a tap
                    if (boneLast?.let { dist2(it, p) > (HIT * 0.3f).let { h -> h * h } } != false) boneMoved = true
                    val id = dragJoint ?: return
                    if (jointLoose) { if (!boneMoved) return; jointLoose = false; setBoneTool { it.copy(selectedJoint = id) } }
                    val (fx, fy) = boneDragLocal(nx, ny) ?: return
                    val from = boneDragFrom ?: return
                    val k = appPrefs.settings.value.boneJointSpeed.coerceIn(0.05f, 1f)
                    val x = from.first.first + (fx - from.second.first) * k
                    val y = from.first.second + (fy - from.second.second) * k
                    editBones(live = true) { r -> r.copy(joints = r.joints.map { if (it.id == id) it.copy(x = x, y = y) else it }) }
                }
                BoneEvent.UP, BoneEvent.CANCEL -> {
                    if (wasHeld()) return
                    if (dragJoint != null && !jointLoose) commit()
                    // a tap on empty room: a new joint there (joined to the selected one)
                    else if (!boneMoved && pts.values.none { dist2(it, p) < JOINT_ROOM * JOINT_ROOM }) addJointAt(nx, ny)
                    dragJoint = null
                }
            }
            BoneMode.CUT -> when (ev) {
                // a line is drawn; let go, the bones it crosses are cut (a tap on one: that one)
                BoneEvent.DOWN -> { boneMoved = false; boneLast = p; boneLoop = listOf(p) }
                BoneEvent.MOVE -> {
                    if (boneLast?.let { dist2(it, p) > (HIT * 0.3f).let { h -> h * h } } != false) boneMoved = true
                    if (boneLoop.lastOrNull()?.let { dist2(it, p) >= 0.006f * 0.006f } == true) boneLoop = boneLoop + p
                }
                else -> {
                    val line = if (boneLoop.lastOrNull() == p) boneLoop else boneLoop + p
                    boneLoop = emptyList()
                    val gone = if (boneMoved) crossedBones(line, boneSystem, pts) else setOfNotNull(boneAt(p, pts, boneSystem))
                    if (gone.isNotEmpty()) editBones { r -> r.copy(bones = r.bones.filter { it.id !in gone }) }
                }
            }
            BoneMode.BRUSH -> if (tool.lasso) {
                boneFinger = if (ev == BoneEvent.UP) null else p
                when (ev) {
                    BoneEvent.DOWN -> boneLoop = listOf(p)
                    BoneEvent.MOVE -> boneLoop = boneLoop + p
                    else -> {
                        val loop = boneLoop; boneLoop = emptyList()
                        if (loop.size < 3) return
                        // the bones with at least half of their length inside
                        val inside = boneSystem.bones.filter { b ->
                            val a = pts[b.a] ?: return@filter false
                            val c = pts[b.b] ?: return@filter false
                            (0..8).count { i -> com.subspace.stickerlab.data.StiffPart.inside(loop, a.first + (c.first - a.first) * i / 8f, a.second + (c.second - a.second) * i / 8f) } >= 5
                        }.map { it.id }.toSet()
                        if (inside.isEmpty()) return showMessage("No bones inside the lasso")
                        val limits = boneLimit(_ui.value.doc.element(tool.elementId))
                        val channels = tool.brushChannels(limits != null)
                        editBones { r -> r.copy(bones = r.bones.map { b -> if (b.id !in inside) b else channels.fold(b) { bb, ch -> lassoBone(bb, ch, tool, limits ?: 0.5f) } }) }
                    }
                }
            } else {
                boneFinger = if (ev == BoneEvent.UP) null else p
                if (ev == BoneEvent.UP) { commit(); return }
                val limits = boneLimit(_ui.value.doc.element(tool.elementId))
                // every value picked in the rail, in one stroke
                val channels = tool.brushChannels(limits != null)
                editBones(live = true) { r ->
                    r.copy(bones = r.bones.map { b ->
                        val a = pts[b.a] ?: return@map b
                        val c = pts[b.b] ?: return@map b
                        val d = kotlin.math.sqrt(segDist2(p, a, c))
                        if (d > tool.radius) b
                        else channels.fold(b) { bb, ch -> brushBone(bb, ch, tool, 1f - d / tool.radius, limits ?: 0.5f) }
                    })
                }
            }
            else -> {}
        }
    }

    // ---- bone animation (Bone Editor › Animate) -----------------------------------------------

    /** A bone being dragged while recording: the pose when it was grabbed, and where the tip and the finger were (local frame units). */
    private class AnimGrab(
        val boneId: String, val index: Int, val angles: FloatArray, val stretch: FloatArray, val anim: BoneAnim,
        val tip: FloatArray, val finger: Pair<Float, Float>, val time: Float,
    )
    private var animGrab: AnimGrab? = null

    /** Loop time of the frame shown (what the keyframes are set at). */
    fun playTime(i: Int = _index.value): Float = i / _ui.value.doc.output.frames.coerceAtLeast(1).toFloat()

    /** Switches recording on / off (Animate mode): bones can be grabbed while it is on. */
    fun setRecording(on: Boolean) {
        val el = _ui.value.boneTool?.elementId?.let { _ui.value.doc.element(it) }
        if (on && el != null && el.mods.none { it.on && it.type == EffectType.BEND }) { showMessage("Switch the Bones effect on to record"); return }
        if (on) { _playing.value = false }
        setBoneTool { it.copy(record = on) }
    }

    /** A touch on the preview in Animate mode: tap = pick a bone; recording: grab it and drag its tip. */
    private fun animGesture(ev: BoneEvent, nx: Float, ny: Float, tool: BoneTool, pts: Map<String, Pair<Float, Float>>, boneSystem: BoneSystem) {
        val p = nx to ny
        val near = HIT * 1.3f
        fun boneAt(): Bone? = boneSystem.bones.mapNotNull { b ->
            val a = pts[b.a] ?: return@mapNotNull null
            val c = pts[b.b] ?: return@mapNotNull null
            b to segDist2(p, a, c)
        }.minByOrNull { it.second }?.takeIf { it.second < near * near }?.first
        when (ev) {
            BoneEvent.DOWN -> {
                boneMoved = false; boneLast = p; animGrab = null
                val b = boneAt() ?: return
                selectBone(tool.elementId, b.id)
                if (!tool.record) return
                val tree = boneSystem.tree()
                val idx = tree.indexOfFirst { it.bone.id == b.id }
                val fl = boneLocal(nx, ny) ?: return
                if (idx < 0) return
                val t = playTime()
                val a0 = boneSystem.anim.angles(tree, t); val s0 = boneSystem.anim.stretches(tree, t)
                animGrab = AnimGrab(b.id, idx, a0, s0, boneSystem.anim, com.subspace.stickerlab.anim.BoneDrag.tip(tree, a0, s0, idx), fl, t)
            }
            BoneEvent.MOVE -> {
                if (boneLast?.let { dist2(it, p) > (HIT * 0.3f).let { h -> h * h } } != false) boneMoved = true
                val g = animGrab ?: return
                val (fx, fy) = boneLocal(nx, ny) ?: return
                val tree = _ui.value.doc.element(tool.elementId)?.boneSystem?.tree() ?: return
                if (g.index !in tree.indices) return
                val (a1, s1) = com.subspace.stickerlab.anim.BoneDrag.solve(
                    tree, g.angles, g.stretch, g.index, g.tip[0] + (fx - g.finger.first), g.tip[1] + (fy - g.finger.second), tool.moveTool,
                )
                // every bone the drag changed gets a key at the playhead
                var an = g.anim
                tree.forEachIndexed { k, tb ->
                    if (kotlin.math.abs(a1[k] - g.angles[k]) > 1e-3f || kotlin.math.abs(s1[k] - g.stretch[k]) > 1e-4f) an = an.withKey(tb.bone.id, g.time, a1[k], s1[k])
                }
                editBones(live = true) { r -> r.copy(anim = an) }
            }
            BoneEvent.UP, BoneEvent.CANCEL -> {
                if (animGrab != null) commit()
                else if (!boneMoved && boneAt() == null) selectBone(tool.elementId, null)
                animGrab = null
            }
        }
    }

    /** Opens the Bone Editor of [elId] in Animate mode, [boneId] picked. */
    fun openBoneAnim(elId: String, boneId: String?) {
        openBoneEditor(elId)
        setBoneTool { it.copy(mode = BoneMode.ANIMATE, locked = true, selectedBone = boneId, weightBone = boneId) }
        _ui.update { it.copy(selectedId = elId, selectedBone = boneId) }
    }

    fun setBoneMove(m: com.subspace.stickerlab.anim.BoneMove) = setBoneTool { it.copy(moveTool = m) }

    /** The bone system's animation changed by [f] ([live] = while dragging a slider or a key, no undo step yet). */
    private fun editAnim(live: Boolean = false, f: (BoneAnim) -> BoneAnim) = editBones(live) { r -> r.copy(anim = f(r.anim)) }

    /** Every animated bone set back to its rest pose at the playhead (a key with no turn and no stretch). */
    fun animRestPose() {
        val t = playTime()
        val boneSystem = _ui.value.boneTool?.elementId?.let { _ui.value.doc.element(it)?.boneSystem } ?: return
        if (boneSystem.anim.tracks.isEmpty()) { showMessage("No bone is animated yet"); return }
        editAnim { an -> an.tracks.fold(an) { acc, tr -> acc.withKey(tr.boneId, t, 0f, 0f) } }
    }

    /** A key for [boneId] at the playhead, holding the pose it has there (the animation does not change). */
    fun animKeyHere(boneId: String) {
        val boneSystem = _ui.value.boneTool?.elementId?.let { _ui.value.doc.element(it)?.boneSystem } ?: return
        val tree = boneSystem.tree()
        val i = tree.indexOfFirst { it.bone.id == boneId }
        if (i < 0) return
        val t = playTime()
        val a = boneSystem.anim.angles(tree, t)[i]; val s = boneSystem.anim.stretches(tree, t)[i]
        editAnim { it.withKey(boneId, t, a, s) }
        setBoneTool { it.copy(selectedKey = null) }
    }

    /** [boneId]'s turn and / or stretch set at the playhead (a key is made when there is none). */
    fun animSetHere(boneId: String, angle: Float? = null, stretch: Float? = null, live: Boolean = true) {
        val boneSystem = _ui.value.boneTool?.elementId?.let { _ui.value.doc.element(it)?.boneSystem } ?: return
        val tree = boneSystem.tree()
        val i = tree.indexOfFirst { it.bone.id == boneId }
        if (i < 0) return
        val t = playTime()
        val a = angle ?: boneSystem.anim.angles(tree, t)[i]; val s = stretch ?: boneSystem.anim.stretches(tree, t)[i]
        editAnim(live) { it.withKey(boneId, t, a, s) }
    }

    /** Key [keyId] of [boneId] changed ([live] = while dragging). */
    fun updateBoneKey(boneId: String, keyId: String, live: Boolean = false, f: (BoneKey) -> BoneKey) =
        editAnim(live) { an -> an.edit(boneId) { ks -> ks.map { if (it.id == keyId) f(it) else it } } }

    fun deleteBoneKey(boneId: String, keyId: String) {
        editAnim { an -> an.edit(boneId) { ks -> ks.filter { it.id != keyId } } }
        setBoneTool { it.copy(selectedKey = null) }
    }

    /** Takes the animation of [boneId] away (the keys). */
    fun clearBoneAnim(elId: String, boneId: String) = edit { d ->
        d.updateElement(elId) { e -> e.copy(boneSystem = e.boneSystem.copy(anim = e.boneSystem.anim.without(setOf(boneId)))) }
    }

    fun setAnimPhysics(elId: String, on: Boolean) = edit { d -> d.updateElement(elId) { e -> e.copy(boneSystem = e.boneSystem.copy(anim = e.boneSystem.anim.copy(physics = on))) } }
    fun setAnimLoop(elId: String, on: Boolean) = edit { d -> d.updateElement(elId) { e -> e.copy(boneSystem = e.boneSystem.copy(anim = e.boneSystem.anim.copy(loop = on))) } }
    fun setAnimOn(elId: String, on: Boolean) = edit { d -> d.updateElement(elId) { e -> e.copy(boneSystem = e.boneSystem.copy(anim = e.boneSystem.anim.copy(on = on))) } }

    /** Goes to the frame nearest key [keyId]'s time (and picks it). */
    fun seekBoneKey(boneId: String, keyId: String) {
        val tool = _ui.value.boneTool
        val d = _ui.value.doc
        val k = d.element(tool?.elementId)?.boneSystem?.anim?.track(boneId)?.keys?.firstOrNull { it.id == keyId } ?: return
        val frames = d.output.frames.coerceAtLeast(1)
        seek(Math.round(k.time * frames).coerceIn(0, frames - 1))
        setBoneTool { it.copy(selectedKey = keyId, selectedBone = boneId) }
    }

    /** Goes to the next ([dir] = 1) or previous (-1) key of the bone picked, round the loop. */
    fun stepBoneKey(dir: Int) {
        val tool = _ui.value.boneTool ?: return
        val keys = _ui.value.doc.element(tool.elementId)?.boneSystem?.anim?.track(tool.selectedBone)?.keys?.sortedBy { it.time }.orEmpty()
        if (keys.isEmpty()) return
        val frames = _ui.value.doc.output.frames.coerceAtLeast(1)
        val now = playTime()
        val eps = 0.5f / frames
        val k = if (dir > 0) keys.firstOrNull { it.time > now + eps } ?: keys.first() else keys.lastOrNull { it.time < now - eps } ?: keys.last()
        seekBoneKey(tool.selectedBone ?: return, k.id)
    }

    /** Cut / Connect: a joint tapped once waits for the second tap. */
    private var bonePendingTap = false

    private fun dist2(a: Pair<Float, Float>, b: Pair<Float, Float>) = (a.first - b.first).let { it * it } + (a.second - b.second).let { it * it }

    private fun segDist2(p: Pair<Float, Float>, a: Pair<Float, Float>, b: Pair<Float, Float>): Float {
        val vx = b.first - a.first
        val vy = b.second - a.second
        val l2 = (vx * vx + vy * vy).coerceAtLeast(1e-9f)
        val t = (((p.first - a.first) * vx + (p.second - a.second) * vy) / l2).coerceIn(0f, 1f)
        return dist2(p, a.first + vx * t to a.second + vy * t)
    }

    /** The bones the drawn [line] goes across ([pts] = where the joints are). */
    private fun crossedBones(line: List<Pair<Float, Float>>, boneSystem: BoneSystem, pts: Map<String, Pair<Float, Float>>): Set<String> = boneSystem.bones.filter { b ->
        val a = pts[b.a] ?: return@filter false
        val c = pts[b.b] ?: return@filter false
        line.zipWithNext().any { (p, q) -> crosses(p, q, a, c) }
    }.map { it.id }.toSet()

    /** Do segments p1-p2 and q1-q2 cross? */
    private fun crosses(p1: Pair<Float, Float>, p2: Pair<Float, Float>, q1: Pair<Float, Float>, q2: Pair<Float, Float>): Boolean {
        fun o(a: Pair<Float, Float>, b: Pair<Float, Float>, c: Pair<Float, Float>) =
            kotlin.math.sign((b.first - a.first) * (c.second - a.second) - (b.second - a.second) * (c.first - a.first))
        return o(p1, p2, q1) != o(p1, p2, q2) && o(q1, q2, p1) != o(q1, q2, p2)
    }

    /** [modId] one step earlier ([up]) or later in the stack; [live] = while dragging (one undo step at the end: [commit]). */
    fun moveMod(modId: String, up: Boolean, live: Boolean = false) = editSel(live) { el ->
        val list = el.mods.toMutableList()
        val i = list.indexOfFirst { it.id == modId }
        // past the Bones (not listed with the effects) to the next one shown
        var j = if (up) i - 1 else i + 1
        while (j in list.indices && list[j].type == EffectType.BEND) j += if (up) -1 else 1
        if (i < 0 || j !in list.indices) el else { val m = list.removeAt(i); list.add(j, m); el.copy(mods = list) }
    }

    /** [modId] all the way to the start ([up], applied first) or the end of the stack (Bones keep their places). */
    fun moveEffectToEnd(modId: String, up: Boolean) = editSel { el ->
        val list = el.mods.toMutableList()
        val i = list.indexOfFirst { it.id == modId }
        if (i < 0) return@editSel el
        val m = list.removeAt(i)
        // the first / last place that is not taken by Bones (they are not listed with the effects)
        val j = if (up) list.indexOfFirst { it.type != EffectType.BEND }.let { if (it < 0) 0 else it }
            else list.indexOfLast { it.type != EffectType.BEND }.let { if (it < 0) list.size else it + 1 }
        list.add(j, m)
        el.copy(mods = list)
    }

    fun deleteMod(modId: String) {
        editSel { el -> el.copy(mods = el.mods.filter { it.id != modId }) }
        edit { Links.prune(it) }
    }

    /** Element [to] can take effect [m] (it holds a picture or passes effects on; text effects only on Text). */
    fun canTakeMod(to: Element, m: Effect): Boolean =
        (to.kind.draws || to.kind == ElementKind.FX_BUNDLE || to.kind == ElementKind.CAMERA || (to.renderStep != com.subspace.stickerlab.data.RenderStep.OWN && com.subspace.stickerlab.data.RenderSteps.has(to.kind))) &&
            (!m.type.isText || to.kind == ElementKind.TEXT) && (m.type != EffectType.BEND || to.kind.pictured)

    /** [d] with the value paths in its links, inputs, curves, ranges and time keys that match [re] replaced. */
    private fun repathed(d: AnimDoc, re: Regex, with: (MatchResult) -> String): AnimDoc {
        val js = LabStore.json
        val part = AnimDoc(links = d.links, globals = d.globals, drivers = d.drivers, ranges = d.ranges, freeSlides = d.freeSlides, steps = d.steps, wholes = d.wholes, menuParts = d.menuParts, markers = d.markers)
        val text = js.encodeToString(AnimDoc.serializer(), part)
        val fixed = re.replace(text, with)
        if (fixed == text) return d
        val p = js.decodeFromString(AnimDoc.serializer(), fixed)
        return d.copy(links = p.links, globals = p.globals, drivers = p.drivers, ranges = p.ranges, freeSlides = p.freeSlides, steps = p.steps, wholes = p.wholes, menuParts = p.menuParts, markers = p.markers)
    }

    /** [to] can take over motion [name]: it moves at all, the motion does something on it, and it has none of that kind yet. */
    fun canTakeMotion(to: Element, name: String): Boolean =
        to.kind != ElementKind.FOLDER && to.kind != ElementKind.FAKE_TIME && name !in to.motion.components() &&
            name !in com.subspace.stickerlab.data.MoreMotionSpecs.useless(to.id == AnimDoc.CAMERA_ID)

    /** Moves motion [name] of element [from] to the end of [to]'s (dropped on its row in the mini hierarchy), with its settings and what points at them. */
    fun moveMotionToElement(from: String, name: String, to: String) {
        val d0 = _ui.value.doc
        val src = d0.element(from) ?: return
        val dst = d0.element(to) ?: return
        if (from == to || !canTakeMotion(dst, name)) return
        edit { d ->
            val moved = d.updateElement(from) { e -> e.copy(motion = e.motion.removed(name)) }
                .updateElement(to) { e -> e.copy(motion = e.motion.taking(name, src.motion)) }
            repathed(moved, Regex("\"e/" + Regex.escape(from) + "/m/" + Regex.escape(name) + "(?=[\"/])")) { "\"e/$to/m/$name" }
        }
        showMessage("${motionTitle(name)} moved to ${dst.name.ifBlank { dst.kind.label }}")
    }

    /**
     * Moves effect [modId] of element [from] onto the top of element [to]'s stack (dropped on its
     * row in the mini hierarchy). What points at the effect's values (links, global values,
     * curves, slider ranges, time keys) moves along. One undo step.
     */
    fun moveEffectToElement(from: String, modId: String, to: String) {
        if (from == to) return
        val d0 = _ui.value.doc
        val src = d0.element(from) ?: return
        val dst = d0.element(to) ?: return
        val m = src.mods.firstOrNull { it.id == modId } ?: return
        if (!canTakeMod(dst, m)) { showMessage("${dst.name.ifBlank { dst.kind.label }} cannot take ${com.subspace.stickerlab.data.EffectSpecs.spec(m.type).label}"); return }
        edit { d ->
            val moved = d.updateElement(from) { e -> e.copy(mods = e.mods.filter { it.id != modId }) }
                .updateElement(to) { e -> e.copy(mods = e.mods + m) }
            // the paths of the effect's values: e/<from>/x|xc|xt/<mod>… → e/<to>/…
            repathed(moved, Regex("\"e/" + Regex.escape(from) + "/(x|xc|xt)/" + Regex.escape(modId) + "(?=[\"/])")) { r -> "\"e/$to/${r.groupValues[1]}/$modId" }
        }
        showMessage("${com.subspace.stickerlab.data.EffectSpecs.spec(m.type).label} moved to ${dst.name.ifBlank { dst.kind.label }}")
    }

    fun duplicateMod(modId: String) = editSel { el ->
        val i = el.mods.indexOfFirst { it.id == modId }
        if (i < 0) el else el.copy(mods = el.mods.toMutableList().apply { add(i + 1, el.mods[i].copy(id = Ids.new("fx"))) })
    }

    // ---- anchors ----------------------------------------------------------------------------

    fun selectAnchor(id: String?) = _ui.update { it.copy(selectedAnchorId = id) }
    fun setShowAnchors(on: Boolean) = _ui.update { it.copy(showAnchors = on) }

    /** A new named anchor; attached to the selected element (at its center) unless [scene]. */
    fun addAnchor(name: String, scene: Boolean): String {
        val el = _ui.value.selected
        val a = Anchor(
            id = Ids.new("an"), name = name.ifBlank { "Anchor ${_ui.value.doc.anchors.size + 1}" },
            elementId = if (scene) null else el?.id,
            x = if (scene || el == null) 0.5f else 0f, y = if (scene || el == null) 0.5f else 0f,
            colorArgb = ANCHOR_COLORS[_ui.value.doc.anchors.size % ANCHOR_COLORS.size],
        )
        edit { it.copy(anchors = it.anchors + a) }
        _ui.update { it.copy(selectedAnchorId = a.id, placing = Placing(Placing.Kind.ANCHOR, a.id, a.name), showAnchors = true) }
        _playing.value = false
        return a.id
    }

    fun deleteAnchor(id: String) {
        edit { d ->
            d.copy(
                anchors = d.anchors.filter { it.id != id },
                // effects that used it fall back to their default point
                elements = d.elements.map { el ->
                    fun fix(r: AnchorRef) = if (r.mode == AnchorMode.NAMED && r.anchorId == id) AnchorRef() else r
                    el.copy(
                        motion = MotionSettings.FX_NAMES.fold(el.motion) { m, n -> m.withFx(n, m.fx(n).copy(anchor = fix(m.fx(n).anchor))) },
                        mods = el.mods.map { it.copy(anchor = fix(it.anchor)) },
                    )
                },
            ).let { Links.prune(it) }
        }
        _ui.update { it.copy(selectedAnchorId = null, placing = it.placing?.takeIf { p -> p.id != id }) }
    }

    /** Re-attaches an anchor to another element (or the frame), keeping its position on screen. */
    fun attachAnchor(id: String, elementId: String?) {
        val d = _ui.value.doc
        val size = previewSize(d).toFloat()
        val a = d.anchor(id) ?: return
        val ev = currentEval(d)
        val w = ev.anchorWorld(id) ?: return
        val na = if (elementId == null) a.copy(elementId = null, x = w.x / size, y = w.y / size) else {
            val inv = MatrixMath.inverse(ev.anchorMatrix(elementId, a.followMove, a.followScale, a.followRotate))
            val l = ev.unstickAnchor(a, elementId, w).let { MatrixMath.map(inv, it.x, it.y) }
            a.copy(elementId = elementId, x = l.x / size, y = l.y / size)
        }
        edit { it.updateAnchor(id) { na } }
    }

    /**
     * Anchor [id] sticks to the picture ([stick]) and / or rides on the closest bone ([bone]),
     * staying where it is on screen now.
     */
    fun setAnchorStuck(id: String, stick: Boolean, bone: Boolean) {
        val d = _ui.value.doc
        val size = previewSize(d).toFloat()
        val a = d.anchor(id) ?: return
        val elementId = a.elementId ?: return
        val ev = currentEval(d)
        val w = ev.anchorWorld(id) ?: return
        val na = a.copy(onBone = stick, catchBone = bone)
        // stays where it is on screen: un-carried with the new settings first
        val f = ev.unstickAnchor(na, elementId, w)
        val l = MatrixMath.map(MatrixMath.inverse(ev.anchorMatrix(elementId, a.followMove, a.followScale, a.followRotate)), f.x, f.y)
        edit { it.updateAnchor(id) { na.copy(x = l.x / size, y = l.y / size) } }
    }

    /** Uses anchor [anchorId] as the pivot of every motion effect of [elementId] (or stops using it). */
    fun useAnchorForMotion(anchorId: String, elementId: String, on: Boolean) = edit { d ->
        d.updateElement(elementId) { el ->
            el.copy(
                motion = MotionSettings.FX_NAMES.fold(el.motion) { m, n ->
                    val fx = m.fx(n)
                    val ref = if (on) AnchorRef(AnchorMode.NAMED, anchorId) else if (fx.anchor.anchorId == anchorId) AnchorRef() else fx.anchor
                    m.withFx(n, fx.copy(anchor = ref))
                },
            )
        }
    }

    // ---- the element's own anchor (pivot) ----------------------------------------------------

    /**
     * Sets [id]'s own anchor (local frame units, 0 / 0 = center) without moving the element: its
     * position is shifted by the change of the anchor's offset under rotation and scale.
     */
    fun setPivot(id: String, on: Boolean, x: Float, y: Float, live: Boolean = false) {
        val f: (AnimDoc) -> AnimDoc = { doc ->
            doc.updateElement(id) { e -> e.withPivot(ElementPivot(on, x, y)) }
        }
        if (live) update(f) else edit(f)
    }

    /** The anchor at a point of the selected element's box: [fx] / [fy] = -1..1 (0 / 0 = center, 0 / 1 = bottom). */
    fun setPivotAt(id: String, fx: Float, fy: Float) {
        val d = _ui.value.doc
        val size = previewSize(d).toFloat()
        val st = currentEval(d).state(id) ?: return
        val hw = if (st.hw > 0f) st.hw else size * 0.1f
        val hh = if (st.hh > 0f) st.hh else size * 0.1f
        setPivot(id, true, fx * hw / size, fy * hh / size)
    }

    /**
     * Constrain of [elId]: keeps the distance to its target as it is at the current frame (the
     * target's point now, in the element's space without its motion).
     */
    fun setConstrainOffset(elId: String) {
        val d0 = _ui.value.doc
        val el = d0.element(elId) ?: return
        val fx = el.motion.constrain
        // where the target is now, the constraint itself left out
        val d = d0.updateElement(elId) { it.copy(motion = it.motion.withFx("constrain", fx.copy(on = false))) }
        val ev = currentEval(d)
        val st = ev.state(elId) ?: return
        val target = ev.refWorld(el, fx.anchor) ?: return
        val local = com.subspace.stickerlab.anim.MatrixMath.map(com.subspace.stickerlab.anim.MatrixMath.inverse(st.rest), target.x, target.y)
        val s = previewSize(d).toFloat()
        edit { doc -> doc.updateElement(elId) { it.copy(motion = it.motion.withFx("constrain", it.motion.constrain.copy(refX = local.x / s, refY = local.y / s, refSet = true))) } }
    }

    /**
     * Hooks [elId] onto anchor [anchorId] with the targeted motion [name] (added, or the one it has gets the
     * new target); null = onto a new anchor in the frame. One that holds on starts where the element is, the others beside
     * it, being placed. Constrain keeps the element where it is now. One undo step.
     */
    fun hookOnto(elId: String, name: String, anchorId: String?) {
        val d0 = _ui.value.doc
        val made = if (anchorId != null) null else {
            val s = previewSize(d0).toFloat()
            val at = currentEval(d0).state(elId)?.let { com.subspace.stickerlab.anim.MatrixMath.map(it.rest, 0f, 0f) }
            val x = at?.let { it.x / s } ?: 0.5f; val y = at?.let { it.y / s } ?: 0.5f
            val holds = name == "constrain" || name == "leash"
            Anchor(
                id = Ids.new("an"), name = "Anchor ${d0.anchors.size + 1}", elementId = null,
                x = x, y = if (holds) y else if (y > 0.3f) y - 0.25f else y + 0.25f,
                colorArgb = ANCHOR_COLORS[d0.anchors.size % ANCHOR_COLORS.size],
            )
        }
        val target = made?.id ?: anchorId ?: return
        update { d ->
            (if (made != null) d.copy(anchors = d.anchors + made) else d).updateElement(elId) { e ->
                val mo = if (name in e.motion.components()) e.motion.switched(name, true) else e.motion.added(name)
                val fx = mo.fx(name)
                e.copy(motion = mo.copy(on = true).withFx(name, fx.copy(anchor = fx.anchor.copy(mode = AnchorMode.NAMED, anchorId = target))))
            }
        }
        if (name == "constrain") setConstrainOffset(elId)
        commit()
        com.subspace.stickerlab.ui.common.Folds.set("mo/$elId/$name", true)
        if (made != null) {
            val place = name != "constrain" && name != "leash"
            _ui.update { it.copy(selectedAnchorId = made.id, showAnchors = true, placing = if (place) Placing(Placing.Kind.ANCHOR, made.id, made.name) else it.placing) }
            if (place) _playing.value = false
        }
        showMessage("${com.subspace.stickerlab.data.MotionSpecs.spec(name)?.label ?: name}: hooked onto ${made?.name ?: d0.anchor(target)?.name ?: "the anchor"}")
    }

    // ---- special motion: linear path and recording ----------------------------------------

    /** Adds a point to the selected element's path (next to the last one) and starts placing it. */
    fun addPathPoint() {
        val el = _ui.value.selected ?: return
        val pts = el.motion.path.points
        val last = pts.lastOrNull()
        val pt = last?.copy(x = last.x + 0.12f) ?: PathPoint()
        editSel { it.copy(motion = it.motion.copy(on = true, path = it.motion.path.copy(on = true, points = pts + pt))) }
        startPlacing(Placing(Placing.Kind.PATH_POINT, "${el.id}#${pts.size}", "Point ${pts.size + 1}"))
    }

    private fun placePathPoint(p: Placing, fx: Float, fy: Float, final: Boolean) {
        val id = p.id.substringBefore('#'); val i = p.id.substringAfter('#').toIntOrNull() ?: return
        val d = _ui.value.doc
        val el = d.element(id) ?: return
        val l = currentEval(d).frameToParent(el, fx, fy)
        update { doc ->
            doc.updateElement(id) { e ->
                val pts = e.motion.path.points
                if (i !in pts.indices) e else e.copy(motion = e.motion.copy(path = e.motion.path.copy(
                    points = pts.toMutableList().also { it[i] = it[i].copy(x = l.x - e.transform.x, y = l.y - e.transform.y) },
                )))
            }
        }
        if (final) commit()
    }

    /** Moves the curve handle of path point "elementId#index" to the finger. */
    private fun placePathHandle(p: Placing, fx: Float, fy: Float, final: Boolean) {
        val id = p.id.substringBefore('#'); val i = p.id.substringAfter('#').toIntOrNull() ?: return
        val d = _ui.value.doc
        val el = d.element(id) ?: return
        val l = currentEval(d).frameToParent(el, fx, fy)
        update { doc ->
            doc.updateElement(id) { e ->
                val pts = e.motion.path.points
                if (i !in pts.indices) e else e.copy(motion = e.motion.copy(path = e.motion.path.copy(
                    curved = true,
                    points = pts.toMutableList().also {
                        val pt = it[i]
                        // a handle exactly on its point would mean "automatic": keep a tiny length
                        var hx = l.x - e.transform.x - pt.x; var hy = l.y - e.transform.y - pt.y
                        if (hx == 0f && hy == 0f) hx = 0.001f
                        it[i] = pt.copy(hx = hx, hy = hy)
                    },
                )))
            }
        }
        if (final) commit()
    }

    /** Recording: finger positions (time, parent space) of the running gesture, and the element's place before it. */
    private var recording: MutableList<Triple<Long, Float, Float>>? = null
    private var recordFrom: Transform? = null

    private fun record(p: Placing, fx: Float, fy: Float, final: Boolean) {
        val d = _ui.value.doc
        val el = d.element(p.id) ?: return
        val l = currentEval(d).frameToParent(el, fx, fy)
        val rec = recording ?: ArrayList<Triple<Long, Float, Float>>().also {
            recording = it; recordFrom = el.transform
            // the old recording would play on top while recording
            update { doc -> doc.updateElement(el.id) { e -> e.copy(motion = e.motion.copy(recorded = e.motion.recorded.copy(on = false))) } }
        }
        rec += Triple(System.nanoTime(), l.x, l.y)
        val from = recordFrom ?: el.transform
        val (_, x0, y0) = rec.first()
        if (!final) {
            // the element follows the finger while recording
            update { doc -> doc.updateElement(el.id) { e -> e.copy(transform = e.transform.copy(x = from.x + l.x - x0, y = from.y + l.y - y0)) } }
            return
        }
        recording = null; recordFrom = null
        if (rec.size < 3) {
            update { doc -> doc.updateElement(el.id) { e -> e.copy(transform = from, motion = e.motion.copy(recorded = el.motion.recorded)) } }
            return
        }
        // evenly in time
        val n = RECORD_SAMPLES
        val t0 = rec.first().first; val t1 = rec.last().first.coerceAtLeast(t0 + 1)
        val xy = ArrayList<Float>(2 * n)
        var j = 0
        for (k in 0 until n) {
            val tt = t0 + (t1 - t0) * k / (n - 1)
            while (j < rec.size - 2 && rec[j + 1].first < tt) j++
            val a = rec[j]; val b = rec[j + 1]
            val f = if (b.first > a.first) ((tt - a.first).toFloat() / (b.first - a.first)).coerceIn(0f, 1f) else 0f
            xy += a.second + (b.second - a.second) * f - x0
            xy += a.third + (b.third - a.third) * f - y0
        }
        update { doc ->
            doc.updateElement(el.id) { e ->
                e.copy(transform = from, motion = e.motion.copy(on = true, recorded = e.motion.recorded.copy(on = true, xy = xy)))
            }
        }
        commit()
        showMessage("Recorded ${"%.1f".format((t1 - t0) / 1e9)} s of movement")
    }

    fun startPlacing(p: Placing?) {
        turnStart = null; placeDrag = null
        recording = null; recordFrom = null
        // only placing an anchor needs the anchors shown (moving / turning an element does not)
        _ui.update { it.copy(placing = p, showAnchors = it.showAnchors || p?.kind?.showsAnchors == true) }
        if (p != null) _playing.value = false
    }

    private fun currentEval(d: AnimDoc): SceneEval =
        FrameRenderer.eval(d, _index.value / d.output.frames.coerceAtLeast(1).toFloat(), previewSize(d), previewCache)

    /** Rotate / scale gesture: the element's center (frame pixels), the finger and the transform where it started. */
    private var turnStart: Triple<PointF, PointF, Transform>? = null

    /** Rotate / scale by dragging: angle and distance of the finger around the element's center, relative to the start. */
    private fun turnAt(p: Placing, fx: Float, fy: Float, final: Boolean) {
        val d = _ui.value.doc
        val size = previewSize(d).toFloat()
        val el = d.element(p.id) ?: return
        val st = turnStart ?: run {
            val rest = currentEval(d).state(el.id)?.rest ?: return
            val pv = el.pivot.takeIf { it.on }
            Triple(MatrixMath.map(rest, (pv?.x ?: 0f) * size, (pv?.y ?: 0f) * size), PointF(fx, fy), el.transform).also { turnStart = it }
        }
        val (c, s0, tr) = st
        val tr2 = if (p.kind == Placing.Kind.ELEMENT_ROTATE) {
            val a0 = Math.toDegrees(atan2((s0.y - c.y).toDouble(), (s0.x - c.x).toDouble()))
            val a1 = Math.toDegrees(atan2((fy - c.y).toDouble(), (fx - c.x).toDouble()))
            var r = (tr.rotation + (a1 - a0)).toFloat()
            while (r > 180f) r -= 360f
            while (r < -180f) r += 360f
            tr.copy(rotation = r)
        } else {
            val d0 = hypot(s0.x - c.x, s0.y - c.y).coerceAtLeast(size * 0.03f)
            val d1 = hypot(fx - c.x, fy - c.y)
            val spec = Props.transformSpec("scale")
            tr.copy(scale = (tr.scale * d1 / d0).coerceIn(spec.min, spec.max))
        }
        update { it.updateElement(el.id) { e -> e.copy(transform = tr2) } }
        if (final) { turnStart = null; commit() }
    }

    /**
     * Free transform: moves the element by ([dx], [dy]) (frame 0..1), scales it by [zoom] and turns
     * it by [degrees]. [final] = end of the gesture (one undo step per gesture).
     */
    fun freeTransform(dx0: Float, dy0: Float, zoom: Float, degrees: Float, final: Boolean) {
        val p = _ui.value.placing?.takeIf { it.kind == Placing.Kind.ELEMENT_FREE }
        if (p != null && (dx0 != 0f || dy0 != 0f || zoom != 1f || degrees != 0f)) {
            // through the camera: the finger's way back in the frame (the view's turn and zoom undone)
            val (dx, dy) = unfilm(dx0, dy0, p.id).let { (x, y) -> unfilm(0f, 0f, p.id).let { (x0, y0) -> (x - x0) to (y - y0) } }
            val d = _ui.value.doc
            val size = previewSize(d).toFloat()
            val el = d.element(p.id) ?: return
            if (el.kind.folderLike || el.kind == ElementKind.BACKGROUND || el.kind == ElementKind.CAMERA) return
            val ev = currentEval(d)
            val tr = el.transform
            val at = ev.parentToFrame(el, tr.x, tr.y)
            val to = ev.frameToParent(el, at.x + dx * size, at.y + dy * size)
            val spec = Props.transformSpec("scale")
            var r = tr.rotation + degrees
            while (r > 180f) r -= 360f
            while (r < -180f) r += 360f
            val tr2 = tr.copy(x = to.x, y = to.y, scale = (tr.scale * zoom).coerceIn(spec.min, spec.max), rotation = r)
            update { it.updateElement(el.id) { e -> e.copy(transform = tr2) } }
        }
        if (final) commit()
    }

    /** The transform where a drag of the transform box began (its element's id with it). */
    private var boxStart: Pair<String, Transform>? = null

    /** The transform box: the selected element moved, scaled and turned by [g] from where the drag began. [final] = end of the drag (one undo step). */
    fun boxTransform(g: BoxDrag, final: Boolean) {
        val el = transformed(_ui.value) ?: run { boxStart = null; return }
        val (_, tr) = boxStart?.takeIf { it.first == el.id } ?: (el.id to el.transform).also { commit(); boxStart = it }
        val d = _ui.value.doc
        var next = tr
        if (g.dx != 0f || g.dy != 0f) {
            // through the camera: the finger's way back in the frame
            val a = unfilm(0f, 0f, el.id); val b = unfilm(g.dx, g.dy, el.id)
            val size = previewSize(d).toFloat()
            val ev = currentEval(d)
            val at = ev.parentToFrame(el, tr.x, tr.y)
            val to = ev.frameToParent(el, at.x + (b.first - a.first) * size, at.y + (b.second - a.second) * size)
            next = next.copy(x = to.x, y = to.y)
        }
        fun by(key: String, v: Float, k: Float) = Props.transformSpec(key).let { sp -> (v * k).coerceIn(minOf(sp.min, v), maxOf(sp.max, v)) }
        if (g.zoomX != 1f) next = next.copy(scaleX = by("scaleX", tr.scaleX, g.zoomX))
        if (g.zoomY != 1f) next = next.copy(scaleY = by("scaleY", tr.scaleY, g.zoomY))
        if (g.zoom != 1f) next = next.copy(scale = by("scale", tr.scale, g.zoom))
        if (g.degrees != 0f) {
            var r = tr.rotation + g.degrees
            while (r > 180f) r -= 360f
            while (r < -180f) r += 360f
            next = next.copy(rotation = r)
        }
        update { it.updateElement(el.id) { e -> e.copy(transform = next) } }
        if (final) { boxStart = null; commit() }
    }

    /** A relative point drag: where the finger went down and where the point was then (frame 0..1). */
    private var placeDrag: Pair<Pair<Float, Float>, Pair<Float, Float>>? = null

    /**
     * Anchor mode: puts the current target at normalized frame position ([nx], [ny]). [final] = end of the gesture.
     * Anchors and other points (effect anchors, the element anchor, path points and handles) move like bone
     * joints: a drag moves them by a share of the finger's way from where they are (fine placing,
     * [AppSettings.boneJointSpeed]); a tap still puts them where it lands.
     */
    fun placeAt(nx0: Float, ny0: Float, final: Boolean) {
        val p = _ui.value.placing ?: return
        // through the camera: where the finger is in the frame
        val (nx, ny) = unfilm(nx0, ny0, placingElement(p, _ui.value.doc))
        val relative = p.kind == Placing.Kind.ANCHOR || p.kind == Placing.Kind.EFFECT_ANCHOR || p.kind == Placing.Kind.PIVOT || p.kind == Placing.Kind.FIELD ||
            p.kind == Placing.Kind.PATH_POINT || p.kind == Placing.Kind.PATH_HANDLE
        // Move tool, relative (setting): the element follows the finger's way from where it is, a tap does nothing
        if (p.kind == Placing.Kind.ELEMENT && appPrefs.settings.value.relativeTransform) {
            val start = placeDrag
            if (start == null) {
                if (final) return
                val d = _ui.value.doc
                val el = d.element(p.id) ?: return
                val size = previewSize(d).toFloat()
                val at = currentEval(d).parentToFrame(el, el.transform.x, el.transform.y)
                placeDrag = (nx to ny) to (at.x / size to at.y / size)
                return
            }
            val (f0, m0) = start
            if (final) placeDrag = null
            placeAbsolute(p, m0.first + nx - f0.first, m0.second + ny - f0.second, final)
            return
        }
        if (relative) {
            val start = placeDrag
            if (start == null) {
                // a tap: right there
                if (final) { placeAbsolute(p, nx, ny, true); return }
                // a drag begins: from where the point is shown now
                val ov = _overlay.value
                val markId = when (p.kind) {
                    Placing.Kind.PIVOT -> "pivot:${p.id}"
                    Placing.Kind.FIELD -> "ff:${p.id}"
                    Placing.Kind.PATH_HANDLE -> "h:${p.id}"
                    else -> p.id
                }
                val mark = (ov.anchors + ov.pivots).firstOrNull { it.id == markId }
                placeDrag = (nx to ny) to (mark?.let { it.x to it.y } ?: (nx to ny))
                return
            }
            val k = appPrefs.settings.value.boneJointSpeed.coerceIn(0.05f, 1f)
            val (f0, m0) = start
            val tx = m0.first + (nx - f0.first) * k
            val ty = m0.second + (ny - f0.second) * k
            if (final) placeDrag = null
            placeAbsolute(p, tx, ty, final)
            return
        }
        placeAbsolute(p, nx, ny, final)
    }

    private fun placeAbsolute(p: Placing, nx: Float, ny: Float, final: Boolean) {
        val d = _ui.value.doc
        val size = previewSize(d).toFloat()
        when (p.kind) {
            Placing.Kind.ELEMENT_ROTATE, Placing.Kind.ELEMENT_SCALE -> { turnAt(p, nx * size, ny * size, final); return }
            Placing.Kind.PATH_POINT -> { placePathPoint(p, nx * size, ny * size, final); return }
            Placing.Kind.PATH_HANDLE -> { placePathHandle(p, nx * size, ny * size, final); return }
            Placing.Kind.RECORD -> { record(p, nx * size, ny * size, final); return }
            Placing.Kind.FIELD -> {
                val el = d.element(p.id.substringBefore('/')) ?: return
                val rest = currentEval(d).state(el.id)?.rest ?: return
                val l = MatrixMath.map(MatrixMath.inverse(rest), nx * size, ny * size)
                val fid = p.id.substringAfter('/')
                update { doc -> doc.updateElement(el.id) { e -> e.copy(forceFields = e.forceFields.map { if (it.id == fid) it.copy(x = l.x / size, y = l.y / size) else it }) } }
                if (final) commit()
                return
            }
            Placing.Kind.PIVOT -> {
                val el = d.element(p.id) ?: return
                val rest = currentEval(d).state(el.id)?.rest ?: return
                val l = MatrixMath.map(MatrixMath.inverse(rest), nx * size, ny * size)
                setPivot(el.id, true, l.x / size, l.y / size, live = !final)
                return
            }
            else -> {}
        }
        val ev = currentEval(d)
        val fx = nx * size; val fy = ny * size
        fun local(elementId: String?, move: Boolean, scale: Boolean, rot: Boolean): Pair<Float, Float> {
            if (elementId == null || d.element(elementId) == null) return nx to ny
            val inv = MatrixMath.inverse(ev.anchorMatrix(elementId, move, scale, rot))
            val l = MatrixMath.map(inv, fx, fy)
            return l.x / size to l.y / size
        }
        update { doc ->
            when (p.kind) {
                Placing.Kind.ANCHOR -> {
                    val a = doc.anchor(p.id) ?: return@update doc
                    // stuck to the picture: where it has to rest so it shows under the finger as the picture is bent now
                    val aEl = a.elementId
                    val (bx, by) = if (a.stuck && aEl != null && d.element(aEl) != null) {
                        val f = ev.unstickAnchor(a, aEl, android.graphics.PointF(fx, fy))
                        MatrixMath.map(MatrixMath.inverse(ev.anchorMatrix(a.elementId, a.followMove, a.followScale, a.followRotate)), f.x, f.y)
                            .let { it.x / size to it.y / size }
                    } else local(a.elementId, a.followMove, a.followScale, a.followRotate)
                    doc.updateAnchor(a.id) { it.copy(x = bx, y = by) }
                }
                Placing.Kind.EFFECT_ANCHOR -> {
                    val ref = Props.anchorRef(doc, p.id) ?: return@update doc
                    val (x, y) = local(Props.elementOf(p.id), ref.followMove, ref.followScale, ref.followRotate)
                    Props.setAnchorRef(doc, p.id, ref.copy(mode = AnchorMode.CUSTOM, x = x, y = y))
                }
                Placing.Kind.ELEMENT -> {
                    val el = doc.element(p.id) ?: return@update doc
                    val tr = el.transform
                    val space = doc.spaceParent(el)
                    if (el.kind.folderLike) return@update doc
                    val (x, y) = ev.frameToParent(el, fx, fy).let { it.x to it.y }
                    doc.updateElement(el.id) { it.copy(transform = tr.copy(x = x, y = y)) }
                }
                else -> doc
            }
        }
        if (final) commit()
    }

    // ---- clipboard ------------------------------------------------------------------------

    private fun label(path: String) = Props.label(_ui.value.doc, path)

    /** Sets the number at [path] to [v] as typed: not cut to its usual range (whole numbers stay whole). */
    fun setNumber(path: String, v: Float) {
        if (!v.isFinite()) return
        edit { Props.setNumber(it, path, v) }
    }

    /** Copies the value at [path] into its clipboard slot. */
    fun copy(path: String) {
        val d = _ui.value.doc
        val e: ClipEntry? = when (Props.type(path)) {
            Props.Type.IMAGE -> null
            Props.Type.NUMBER -> Props.number(d, path)?.let { ClipEntry(ClipKind.NUMBER, label(path), path, projectId, number = it) }
            Props.Type.COLOR -> Props.color(d, path)?.let { ClipEntry(ClipKind.COLOR, label(path), path, projectId, color = it) }
            Props.Type.TEXT -> Props.text(d, path)?.let { ClipEntry(ClipKind.TEXT, label(path), path, projectId, text = it) }
            Props.Type.ANCHOR -> Props.anchorRef(d, path)?.let { r ->
                ClipEntry(ClipKind.ANCHOR, label(path), path, projectId, anchorRef = r, anchor = if (r.mode == AnchorMode.NAMED) d.anchor(r.anchorId) else null)
            }
            Props.Type.EFFECT -> {
                val el = d.element(Props.elementOf(path))
                if (path.split('/').size == 3) {
                    // all effects (not the Bones: they belong to the bone system)
                    val all = el?.mods?.filter { it.type != EffectType.BEND }.orEmpty()
                    if (all.isEmpty()) null else ClipEntry(ClipKind.EFFECT, "${el!!.name} › all effects (${all.size})", path, projectId, mods = all)
                } else {
                    val m = el?.mod(path.substringAfterLast('/'))
                    m?.let { ClipEntry(ClipKind.EFFECT, label(path), path, projectId, mods = listOf(it)) }
                }
            }
            Props.Type.MOTION -> {
                val el = d.element(Props.elementOf(path)) ?: return
                val parts = path.split('/')
                if (parts.size >= 4) when (parts[3]) {
                    // the special motions: the whole component (points, playback, speed curve)
                    "path" -> ClipEntry(ClipKind.MOTION, label(path), path, projectId, fxName = "path", path = el.motion.path)
                    "recorded" -> ClipEntry(ClipKind.MOTION, label(path), path, projectId, fxName = "recorded", recorded = el.motion.recorded)
                    // a standard motion: its values, pivot and speed curve
                    else -> ClipEntry(ClipKind.MOTION, label(path), path, projectId, fxName = parts[3], fx = el.motion.fx(parts[3]))
                }
                else ClipEntry(ClipKind.MOTION, label(path), path, projectId, motion = el.motion, motionSpace = el.motionSpace)
            }
            Props.Type.PARTICLES -> d.element(Props.elementOf(path))?.let {
                ClipEntry(ClipKind.PARTICLES, label(path), path, projectId, particles = it.particles, particleColors = it.particleColors, particleLayers = it.particleLayers)
            }
            Props.Type.OTHER -> null
        }
        if (e == null) { showMessage("Nothing to copy"); return }
        clipboard.put(e)
        showMessage("Copied: ${e.label}")
    }

    /** Copies all effects of an element as one entry. */
    fun copyAllEffects(elementId: String) {
        val el = _ui.value.doc.element(elementId) ?: return
        if (el.mods.isEmpty()) { showMessage("No effects to copy"); return }
        clipboard.put(ClipEntry(ClipKind.EFFECT, "${el.name} › all effects (${el.mods.size})", "e/$elementId", projectId, mods = el.mods))
        showMessage("Copied ${el.mods.size} effects")
    }

    fun copyAnchor(id: String) {
        val a = _ui.value.doc.anchor(id) ?: return
        clipboard.put(ClipEntry(ClipKind.ANCHOR, "Anchor ${a.name}", "", projectId, anchor = a, anchorRef = AnchorRef(AnchorMode.NAMED, a.id)))
        showMessage("Copied anchor ${a.name}")
    }

    fun copyLink(link: PropLink) {
        clipboard.put(ClipEntry(ClipKind.LINK, "Link ${label(link.source)} → …", link.source, projectId, link = link))
        showMessage("Copied link (paste it on another value)")
    }

    /** Pastes [e] onto [path] (the value / effect / motion there is overwritten). */
    fun paste(e: ClipEntry, path: String) {
        val d = _ui.value.doc
        when (e.kind) {
            ClipKind.NUMBER -> edit { Props.setNumber(it, path, e.number) }
            ClipKind.COLOR -> edit { Props.setColor(it, path, e.color) }
            ClipKind.TEXT -> edit { Props.setText(it, path, e.text) }
            ClipKind.ANCHOR -> pasteAnchor(e, path)
            ClipKind.EFFECT -> {
                val elId = Props.elementOf(path) ?: return
                val modId = path.split('/').getOrNull(3)
                val m = e.mods.firstOrNull() ?: return
                if (Props.type(path) == Props.Type.EFFECT && modId != null && e.mods.size == 1) {
                    edit { it.updateElement(elId) { el -> el.updateMod(modId) { old -> m.copy(id = old.id) } } }
                } else if (modId == null && Props.type(path) == Props.Type.EFFECT) {
                    // all effects: replaced by the copied ones (the Bones stay)
                    edit { it.updateElement(elId) { el -> el.copy(mods = el.mods.filter { x -> x.type == EffectType.BEND } + e.mods.map { x -> x.copy(id = Ids.new("fx")) }) } }
                    edit { Links.prune(it) }
                } else pasteEffectsAsNew(e, elId)
            }
            ClipKind.MOTION -> {
                val elId = Props.elementOf(path) ?: return
                val parts = path.split('/')
                edit {
                    val eMo = e.motion; val ePath = e.path; val eRec = e.recorded; val eFx = e.fx
                    it.updateElement(elId) { el ->
                        when {
                            eMo != null -> el.copy(motion = eMo, motionSpace = e.motionSpace ?: el.motionSpace)
                            ePath != null -> el.copy(motion = el.motion.copy(path = ePath))
                            eRec != null -> el.copy(motion = el.motion.copy(recorded = eRec))
                            // a standard motion only onto a standard motion
                            eFx != null && parts.size >= 4 && parts[3] in com.subspace.stickerlab.data.MotionSettings.FX_NAMES ->
                                el.copy(motion = el.motion.withFx(parts[3], eFx))
                            eFx != null && parts.size >= 4 -> el
                            eFx != null -> el.copy(motion = el.motion.withFx(e.fxName, eFx))
                            else -> el
                        }
                    }
                }
            }
            ClipKind.PARTICLES -> {
                val elId = Props.elementOf(path) ?: return
                edit { it.updateElement(elId) { el -> el.copy(particles = e.particles, particleColors = e.particleColors, particleLayers = e.particleLayers) } }
            }
            ClipKind.LINK -> pasteLink(e, path)
            ClipKind.CURVE, ClipKind.ELEMENT -> {}
            ClipKind.VALUE_CURVE -> pasteDriver(e, path, linked = false)
        }
        if (d != _ui.value.doc) showMessage("Pasted ${e.label}")
    }

    /** Appends the copied effect(s) to an element (as new effects). */
    fun pasteEffectsAsNew(e: ClipEntry, elementId: String) {
        if (e.mods.isEmpty()) return
        edit { it.updateElement(elementId) { el -> el.copy(mods = el.mods + e.mods.map { m -> m.copy(id = Ids.new("fx")) }) } }
    }

    /** The copied effect(s) as new ones right under effect [modId] of [elementId]. */
    fun pasteEffectsUnder(e: ClipEntry, elementId: String, modId: String) {
        if (e.mods.isEmpty()) return
        edit {
            it.updateElement(elementId) { el ->
                val at = el.mods.indexOfFirst { m -> m.id == modId }.coerceAtLeast(0)
                el.copy(mods = el.mods.take(at) + e.mods.map { m -> m.copy(id = Ids.new("fx")) } + el.mods.drop(at))
            }
        }
        showMessage("Pasted: ${e.label}")
    }

    private fun pasteAnchor(e: ClipEntry, path: String) {
        var ref = e.anchorRef ?: AnchorRef()
        edit { d0 ->
            var d = d0
            // a named anchor from another project: bring it along
            if (ref.mode == AnchorMode.NAMED && d.anchor(ref.anchorId) == null) {
                val a = e.anchor
                if (a == null) ref = AnchorRef() else {
                    val na = a.copy(id = Ids.new("an"), elementId = a.elementId?.takeIf { d.element(it) != null })
                    d = d.copy(anchors = d.anchors + na)
                    ref = ref.copy(anchorId = na.id)
                }
            }
            Props.setAnchorRef(d, path, ref)
        }
    }

    // ---- links ------------------------------------------------------------------------------

    /** Links [target] to the value [e] was copied from (same project only). */
    fun linkFrom(e: ClipEntry, target: String) {
        val d = _ui.value.doc
        if (e.projectId != projectId || e.sourcePath.isEmpty() || !Props.exists(d, e.sourcePath)) {
            showMessage("The copied value is from another project: paste it instead"); return
        }
        if (!Links.compatible(e.sourcePath, target)) { showMessage("These values can't be linked"); return }
        addLink(PropLink(kind = Links.kindFor(target), source = e.sourcePath, target = target))
    }

    private fun pasteLink(e: ClipEntry, target: String) {
        val l = e.link ?: return
        val d = _ui.value.doc
        val source = if (e.projectId == projectId && Props.exists(d, l.source)) l.source else null
        if (source == null) { showMessage("The link's source is in another project"); return }
        if (!Links.compatible(source, target)) { showMessage("These values can't be linked"); return }
        addLink(l.copy(id = Ids.new("ln"), target = target, kind = Links.kindFor(target)))
    }

    fun addLink(l: PropLink) {
        edit { d -> d.copy(links = d.links.filter { it.target != l.target } + l) }
        showMessage("Linked: ${label(l.target)} ← ${label(l.source)}")
    }

    fun updateLink(id: String, live: Boolean = false, f: (PropLink) -> PropLink) {
        val g: (AnimDoc) -> AnimDoc = { d -> d.copy(links = d.links.map { if (it.id == id) f(it) else it }) }
        if (live) update(g) else edit(g)
    }

    fun removeLink(id: String) {
        // a linked element's setting: kept its own from now on
        if (id.startsWith(Links.ELEMENT_LINK)) { unlinkSetting(id.removePrefix(Links.ELEMENT_LINK)); return }
        edit { d -> d.copy(links = d.links.filter { it.id != id }) }
    }

    /** Removes the curve ([random]: the random values) of the value at [path], with its settings. */
    fun removeDriver(path: String, random: Boolean = false) = edit { d -> d.copy(drivers = d.drivers.filter { !it.isOf(path, random) }) }

    /** Random values over the loop ([random]) or a curve for the number at [path]: switched on or off, its settings are kept. */
    fun switchDriver(path: String, random: Boolean, on: Boolean) = edit { d -> com.subspace.stickerlab.data.Drivers.switched(d, path, random, on) }

    private fun com.subspace.stickerlab.data.ValueDriver.isOf(path: String, random: Boolean) = this.path == path && (mode == com.subspace.stickerlab.data.DriveMode.RANDOM) == random

    /** [parts] ([com.subspace.stickerlab.data.MenuParts]) of the settings of the value at [path] also show in the menus, or no more. */
    fun setMenuParts(path: String, parts: List<String>, on: Boolean) {
        // a node's value has a menu only as an Input of its effect: it becomes one
        val node = if (on) nodeExposable(_ui.value.doc, path) else null
        var new = false
        edit { d ->
            val e = com.subspace.stickerlab.data.MenuParts.set(d, path, parts, on)
            if (node == null) e else e.updateElement(node.first) { el -> el.updateMod(node.second) { m ->
                val g = m.graph ?: com.subspace.stickerlab.data.NodeDefaults.graph
                if (node.third in g.exposed) m else { new = true; m.copy(graph = g.withExposed(node.third, true)) }
            } }
        }
        if (new) showMessage("Now also an Input: it shows in the effect's settings")
    }

    /** The number at [path] as it is without having been touched: its default, no curve and no random values. */
    fun resetValue(path: String) = edit { d ->
        val e = com.subspace.stickerlab.data.Drivers.switched(d, path, random = true, on = false).let { x -> x.copy(drivers = x.drivers.filter { it.path != path }) }
        Props.spec(e, path)?.let { Props.setNumber(e, path, it.default) } ?: e
    }

    /** The number at [path] is held to whole numbers (now too), or no more. */
    fun setWhole(path: String, on: Boolean) = edit { d ->
        val e = d.copy(wholes = d.wholes - path + if (on) listOf(path) else emptyList())
        val now = Props.number(e, path)
        if (on && now != null) Props.setNumber(e, path, Math.round(now).toFloat()) else e
    }

    /** The handles of the emitter on the preview: [values] of the particle settings as dragged. */
    fun emitterDrag(values: Map<String, Float>, final: Boolean) {
        if (values.isNotEmpty()) editSel(live = true) { el ->
            // a random direction: its whole range turns with the arrow
            val rz = values["direction"]?.let { com.subspace.stickerlab.data.ParticleSpecs.randomField(el, "direction") }
            if (rz == null) return@editSel el.copy(particles = el.particles + values)
            val (lo, hi) = rz.range(el)
            val by = values.getValue("direction") - (lo + hi) / 2f
            el.copy(particles = el.particles + values.filterKeys { it != "direction" } + (rz.loKey to lo + by) + (rz.hiKey to hi + by))
        }
        if (final) commit()
    }

    /** Copies the curve over time of [path] (Layers › Timeline). */
    fun copyDriver(path: String, random: Boolean = false) {
        val d = _ui.value.doc
        val dr = com.subspace.stickerlab.data.Drivers.run { if (random) random(d, path) else curve(d, path) }?.resolved(d) ?: return
        clipboard.put(ClipEntry(ClipKind.VALUE_CURVE, "${label(path)} curve", path, projectId, driver = dr))
        showMessage("Value curve copied")
    }

    /**
     * Pastes a copied value curve onto [path] (added when it has none). [linked]: both values
     * then share one global curve (the copied one's, or a new one made from it), so editing
     * either changes both.
     */
    fun pasteDriver(e: ClipEntry, path: String, linked: Boolean) {
        val src = e.driver ?: return
        val d0 = _ui.value.doc
        if (!com.subspace.stickerlab.data.Drivers.drivable(d0, path)) return
        val sameProject = e.projectId == projectId
        var varId = src.variable?.takeIf { sameProject && com.subspace.stickerlab.data.Variables.of(d0, it) != null }
        var vars = d0.variables
        var drivers = d0.drivers
        if (linked && varId == null) {
            val type = com.subspace.stickerlab.data.VarType.CURVE
            val v = com.subspace.stickerlab.data.GlobalVariable(
                name = com.subspace.stickerlab.data.Variables.freeName(d0, type), type = type,
                points = src.points, shape = src.shape, repeats = src.repeats,
            )
            vars = vars + v
            varId = v.id
            // the source uses it too (when it is still here)
            if (sameProject) drivers = drivers.map { if (it.isOf(e.sourcePath, false)) it.copy(variable = v.id) else it }
        }
        val pasted = src.copy(
            id = com.subspace.stickerlab.data.Ids.new("dr"), path = path,
            variable = if (linked || (sameProject && src.variable != null)) varId else null,
        ).let { if (it.variable == null) it.copy(points = src.points, shape = src.shape, repeats = src.repeats) else it }
        edit { d -> d.copy(variables = vars, drivers = drivers.filter { !it.isOf(path, pasted.mode == com.subspace.stickerlab.data.DriveMode.RANDOM) } + pasted) }
        showMessage(if (linked) "Value curve pasted, linked (one global curve)" else "Value curve pasted")
    }

    fun updateDriver(path: String, live: Boolean = false, random: Boolean = false, f: (com.subspace.stickerlab.data.ValueDriver) -> com.subspace.stickerlab.data.ValueDriver) {
        val g: (AnimDoc) -> AnimDoc = { d -> d.copy(drivers = d.drivers.map { if (it.isOf(path, random)) f(it) else it }) }
        if (live) update(g) else edit(g)
    }

    // ---- playback -------------------------------------------------------------------------

    fun setPlaying(on: Boolean) { _playing.value = on }

    /** The app is not on the screen: nothing is played or drawn for the editor until it is back (exports go on). */
    private val _away = MutableStateFlow(false)
    val away: StateFlow<Boolean> = _away.asStateFlow()
    fun setAway(on: Boolean) { _away.value = on }

    /** Waits while the app is not on the screen, and while an export renders: it needs the GPU, the cores and the memory. Asked before every picture the editor draws. */
    private suspend fun here() {
        if (_away.value || _ui.value.exporting) kotlinx.coroutines.flow.combine(_away, _ui) { away, u -> !away && !u.exporting }.first { it }
    }

    fun seek(i: Int) {
        _playing.value = false
        _index.value = i.coerceIn(0, _ui.value.doc.output.frames - 1)
    }

    /** [d] frames on (back when negative), round the loop; playback stops. */
    fun stepFrame(d: Int) = seek((_index.value + d).mod(_ui.value.doc.output.frames.coerceAtLeast(1)))

    /** To the next ([dir] = 1) or previous (-1) marker, round the loop. */
    fun jumpMarker(dir: Int) {
        val d = _ui.value.doc
        val frames = d.output.frames.coerceAtLeast(1)
        val at = d.markers.map { Math.round(it.time * frames - 0.5f).coerceIn(0, frames - 1) }.distinct().sorted()
        if (at.isEmpty()) return
        val i = _index.value
        seek(if (dir > 0) at.firstOrNull { it > i } ?: at.first() else at.lastOrNull { it < i } ?: at.last())
    }

    /** What stays visible while the selected element shows alone ([setFocusMode]); null: everything does. */
    fun focusShown(u: EditorUi): Set<String>? {
        val sel = u.selected?.id?.takeIf { u.focusMode && it != AnimDoc.CAMERA_ID } ?: return null
        return descendants(u.doc, sel) + sel
    }

    /** Ticks at the GIF's frame rate; renders the frame due (cached while the document is unchanged). */
    private fun startLoop() {
        loop?.cancel()
        loop = viewModelScope.launch {
            var shownDoc: AnimDoc? = null
            var shownIndex = -1
            var shownSel: String? = null
            var shownAnchors = false
            var shownAnchor: String? = null
            var shownBones: Any? = null
            var shownCam = false
            var shownPhys = -1
            var shownView: AnimDoc? = null
            while (isActive) {
                here()
                val start = System.nanoTime()
                val u0 = _ui.value
                // the live physics draws its own frames meanwhile
                if (physJob?.isActive == true) { delay(16); continue }
                val doc = previewDoc(u0)
                // the Bone Editor never looks through the camera
                val u = if (u0.boneTool != null && u0.cameraView) u0.copy(cameraView = false) else u0
                val frames = doc.output.frames.coerceAtLeast(1)
                if (_index.value >= frames) _index.value = 0
                if (_playing.value && shownIndex >= 0 && shownDoc != null) {
                    _index.value = nextPlayed(_index.value, frames)
                }
                val i = _index.value
                // the selected element is the one being edited: kept apart, its effect stack split (LayerHistory.focus)
                com.subspace.stickerlab.anim.LayerHistory.focus = u.selectedId
                perfMeter.seen(doc)
                val showAnchors = u.showAnchors || u.placing?.kind?.showsAnchors == true
                val boneKey = listOf(u.boneTool, boneFinger, boneLoop, boneLinkFrom to bonePendingTap, u.selectedBone, appPrefs.settings.value.boneShowBones, appPrefs.settings.value.boneAllNames, appPrefs.settings.value.noiseOverlay)
                val phys = physEpoch
                if (doc !== shownView && doc != shownDoc || i != shownIndex || u.selectedId != shownSel || showAnchors != shownAnchors || u.selectedAnchorId != shownAnchor || boneKey != shownBones || u.cameraView != shownCam || phys != shownPhys ||
                    // the finished buffers are there for the frame that showed a first look
                    (draftShown == i && (draftReady == i || cachedFrame(doc, i, u.cameraView) != null))
                ) {
                    fun shown() {
                        perfMeter.shown(doc, _playing.value)
                        val now = System.nanoTime()
                        if (perfLog && _playing.value && lastShownAt != 0L && now - lastShownAt > 100_000_000L) android.util.Log.d(
                            "StickerLabPerf", "playback paused %.0f ms before frame %d (%s, last live draw %.0f ms, %.0f ms after the last edit)".format(
                                (now - lastShownAt) / 1e6, i, if (cachedFrame(doc, i, u.cameraView) != null) "cached" else "drawn live", lastLiveMs,
                                if (lastEditAt == 0L) -1.0 else (now - lastEditAt) / 1e6,
                            ),
                        )
                        lastShownAt = now
                        shownCam = u.cameraView; shownPhys = phys; shownView = doc
                        shownDoc = doc; shownIndex = i; shownSel = u.selectedId; shownAnchors = showAnchors; shownAnchor = u.selectedAnchorId; shownBones = boneKey
                    }
                    // through the camera: the edit marks are put where the camera shows what they mark
                    fun overlay() = if (u.cameraView) evalFor(doc, i).let { ev -> filmed(overlayBase(doc, i, u, showAnchors, ev).copy(boneSystem = boneMarks(doc, i, u)), doc, u, ev) } else overlayAt(doc, i, u, showAnchors)
                    // stepped rendering: while playing, a frame not drawn yet shows the one before it
                    // (drawn first, every second one) instead of waiting; the workers fill the gaps
                    val ready = cachedFrame(doc, i, u.cameraView)
                        ?: if (stepped && _playing.value && frames > 1) cachedFrame(doc, if (i == 0) (frames - 1).let { it - it % playEvery } else (i - playEvery).coerceAtLeast(0), u.cameraView) else null
                    if (ready != null) {
                        draftShown = -1
                        // rendered already (ahead of playback): shown right away, even while a frame is still being drawn
                        _overlay.value = withContext(Dispatchers.Default) { overlay() }
                        _frame.value = ready
                        shownStamp++
                        shown()
                    } else if (drawing?.isActive != true) {
                        // drawn in the background: the frame on screen stays (and playback keeps its pace) until it is done
                        val stamp = shownStamp
                        drawingSince = System.nanoTime()
                        if (draftReady == i) draftReady = -1
                        drawing = launch {
                            val r = withContext(renderThread) { frameAt(doc, i, u.cameraView)?.let { it to overlay() } }
                            // a frame shown since (rendered ahead) is newer than this one
                            // null = the pictures are not loaded yet: tried again next tick
                            if (shownStamp != stamp || r == null) return@launch
                            _frame.value = r.first; _overlay.value = r.second
                            shownStamp++
                            shown()
                        }
                    }
                }
                publishCachedFrames()
                // the spinner only for waits that can be seen
                _rendering.value = drawing?.isActive == true && System.nanoTime() - drawingSince > SPINNER_DELAY_MS * 1_000_000
                // (a frame that stands for several stays as long as they would)
                val frameMs = if (_playing.value) Math.round(doc.output.frameMs * (nextPlayed(i, frames).let { if (it == 0) frames else it } - i)).toLong() else 30L
                val spent = (System.nanoTime() - start) / 1_000_000
                delay(max(4L, frameMs - spent))
            }
        }
    }

    /**
     * The [FrameCache] of [doc] as shown now (made, and filled ahead of playback, when the document
     * changed). Main thread: so the cache and its workers are only ever replaced from one place.
     */
    /** Each element's effect ids as last shown ([dropRemoved]). */
    private var shownFx: Map<String, Set<String>> = emptyMap()

    /**
     * Frees the kept layers of what was removed since [doc] was last shown: deleted elements, and
     * elements that lost an effect (their layers were drawn with it). Hiding keeps them.
     */
    private fun dropRemoved(doc: AnimDoc) {
        val now = doc.elements.associate { e -> e.id to e.mods.mapTo(HashSet()) { it.id } }
        val before = shownFx
        shownFx = now
        if (before.isEmpty()) return
        if (before.keys.any { it !in now }) com.subspace.stickerlab.anim.LayerCache.dropMissing(now.keys + doc.camera.id)
        for ((id, fx) in now) {
            val old = before[id] ?: continue
            if (old.any { it !in fx }) com.subspace.stickerlab.anim.LayerCache.dropOwner(id)
        }
    }

    private fun frameCacheFor(doc: AnimDoc, i: Int, cameraView: Boolean): FrameCache {
        var fc = frameCache
        if (fc?.doc !== doc) dropRemoved(doc)
        val gpu = GpuFx.enabled
        if (fc == null || !fc.matches(doc, imagesVersion, cameraView, gpu)) {
            val n = doc.output.frames.coerceAtLeast(0)
            if (fc != null && previewSize(fc.doc) != previewSize(doc)) {
                previewCache.clear()
                com.subspace.stickerlab.anim.LayerCache.clear()
            }
            val bytesPerFrame = previewFrameBytes(previewSize(doc))
            // at most MAX_FRAMES frames however small: each is a bitmap of its own (a memory mapping
            // of the process, which has only about 65 000 of them)
            val fit = (frameBytes / bytesPerFrame).toInt().coerceIn(1, MAX_FRAMES)
            // the one shown so far stays at hand (undo, a value set back), as far as memory allows
            // (one without a frame, as a dragged slider leaves many, would only push those with frames out)
            if (fc != null && !fc.windowed && fc.drawn() > 0) recentCaches.addLast(fc)
            val again = recentCaches.lastOrNull { it.matches(doc, imagesVersion, cameraView, gpu) }
            if (again != null) recentCaches.remove(again)
            var keepBytes = min(frameBytes, MAX_FRAMES.toLong() * bytesPerFrame) - min(n, fit).toLong() * bytesPerFrame
            keepBytes = keepBytes.coerceAtLeast(0)
            val it = recentCaches.descendingIterator()
            var kept = 0
            while (it.hasNext()) {
                val r = it.next()
                val cacheBytes = r.n.toLong() * previewFrameBytes(previewSize(r.doc))
                if (r.version != imagesVersion || kept >= RECENT_CACHES || cacheBytes > keepBytes) it.remove()
                else { keepBytes -= cacheBytes; kept++ }
            }
            // the whole loop when it fits, else a window ahead of the playhead
            val window = if (n <= fit) n else fit - 1
            fc = again ?: FrameCache(doc, imagesVersion, cameraView, gpu, n, window).also { new ->
                if (!new.windowed) new.from = recentCaches.filter { it.n == n && it.cam == cameraView && it.gpu == gpu && it.version == imagesVersion && previewSize(it.doc) == previewSize(doc) }
                    .maxByOrNull { it.drawn() }
            }
            frameCache = fc
            renderAhead(fc)
        }
        if (fc.windowed) {
            // frames the playhead has passed (or left by a seek) make room for those ahead
            for (j in 0 until fc.n) if (!fc.keeps(j, i)) fc.frames.set(j, null)
        }
        return fc
    }

    /** Updates [cachedFrames] from the current [FrameCache] (only when a frame came or went). */
    private fun publishCachedFrames() {
        val fc = frameCache
        val n = fc?.frames?.length() ?: 0
        val old = _cachedFrames.value
        // (a frame playback skips counts as the one shown in its place)
        fun has(j: Int) = fc!!.frames.get(j) != null || fc.frames.get(j - j % playEvery) != null
        var same = old.size == n
        if (same) for (j in 0 until n) if (old[j] != has(j)) { same = false; break }
        if (!same) {
            val now = BooleanArray(n) { has(it) }
            _cachedFrames.value = now
            if (perfLog && n > 0 && lastEditAt != 0L && now.all { it } && !old.all { it }) android.util.Log.d(
                "StickerLabPerf", "all %d frames cached %.0f ms after the last edit".format(n, (System.nanoTime() - lastEditAt) / 1e6),
            )
        }
    }

    /** Frame [i] if it is rendered already (no waiting); null = it has to be drawn ([frameAt]). */
    private fun cachedFrame(doc: AnimDoc, i: Int, cameraView: Boolean): ImageBitmap? {
        val fc = frameCacheFor(doc, i, cameraView)
        return if (i < fc.frames.length()) fc.frames.get(i) else null
    }

    /** Renders frame [i] (render thread), unless it was rendered already; kept in the [FrameCache]. */
    private fun frameAt(doc: AnimDoc, i: Int, cameraView: Boolean): ImageBitmap? {
        if (previews.isEmpty() && doc.elements.any { it.isImage }) return null
        com.subspace.stickerlab.anim.LayerCache.updateBudget(ctx)
        val fc = frameCache?.takeIf { it.matches(doc, imagesVersion, cameraView, GpuFx.enabled) }
        val gpu = GpuFx.enabled
        if (fc != null && i < fc.frames.length()) fc.frames.get(i)?.let { return it }
        val t0 = System.nanoTime()
        liveRenders.incrementAndGet()
        var draft = false
        val img = try {
            val r = editorRenderer(previewSize(doc))
            // its GPU work goes before the look-ahead workers' (GpuFx.live)
            synchronized(r) { GpuFx.live { r.render(previewCache, doc, i, doc.output.frames, cameraView) }.also { draft = com.subspace.stickerlab.anim.Buffers.draftDrawn } }.asImageBitmap()
        } finally {
            liveRenders.decrementAndGet()
        }
        val took = System.nanoTime() - t0
        lastLiveMs = took / 1e6
        perfMeter.drawn(took)
        perfNanos += took
        if (++perfCount == 30) {
            android.util.Log.d("StickerLabPerf", "preview frame %.1f ms (gpu rendering %s)".format(perfNanos / 1e6 / perfCount, if (gpu) "on" else "off"))
            perfNanos = 0L; perfCount = 0
        }
        draftShown = if (draft) i else -1
        // (a first look at buffers not run yet: drawn again once they are)
        if (!draft && fc != null && i < fc.frames.length() && fc.keeps(i, _index.value)) fc.put(i, img) { fc.keeps(it, _index.value) }
        return img
    }

    /** Frames of [fc] that look as they did before the edit ([com.subspace.stickerlab.anim.FrameReuse]) are not drawn again. */
    private fun takeUnchanged(fc: FrameCache) {
        val old = fc.from ?: return
        fc.from = null
        val same = com.subspace.stickerlab.anim.FrameReuse.same(old.doc, fc.doc, previewSize(fc.doc), previewCache) ?: return
        for (i in same.indices) if (same[i]) old.frames.get(i)?.let { fc.frames.compareAndSet(i, null, it) }
    }

    /** Power save: waits here while playback is paused (Settings › Power save). */
    private suspend fun awaitAhead() {
        here()
        if (!_away.value && (!appPrefs.settings.value.powerSave || _playing.value)) return
        kotlinx.coroutines.flow.combine(appPrefs.settings, _playing, _away) { s, p, away -> !away && (!s.powerSave || p) }.first { it }
    }

    /**
     * After a change, fills [fc] ahead of the playhead on background workers (own renderers, other
     * cores), so playback is smooth again long before it has gone round the loop once. Waits until
     * the document has settled (a slider being dragged changes it every few ms: those frames are
     * never needed), and stops as soon as a newer document is shown.
     */
    private fun renderAhead(fc: FrameCache) {
        val prev = ahead
        ahead = viewModelScope.launch(aheadThreads) {
            // the workers of the last document must be done before their renderers are used again;
            // waited for even if this run is cancelled meanwhile (else the next run would only wait
            // for this one, not for those still drawing, and two threads would share a renderer)
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { prev?.cancelAndJoin() }
            val n = fc.frames.length()
            if (n == 0) return@launch
            // no filling ahead while an export renders: it needs the memory
            _ui.first { !it.exporting }
            delay(AHEAD_SETTLE_MS)
            if (frameCache !== fc) return@launch
            takeUnchanged(fc)
            bufferShown(fc)
            awaitAhead()
            if (frameCache !== fc) return@launch
            // frames that repeat are drawn once ([FrameCache.put])
            fc.period = com.subspace.stickerlab.anim.LoopPeriod.cached(fc.doc, previewSize(fc.doc), previewCache).scene.coerceAtMost(n)
            if (fc.windowed) { fillWindow(fc); return@launch }
            // something held in an add menu for a look: only what is about to be shown; the rest of
            // the loop once it is kept (most are let go of again)
            if (_trying.value != null) fillWindow(fc, TRY_AHEAD.coerceAtMost(n - 1)) { _trying.value != null }
            if (frameCache !== fc) return@launch
            val from = _index.value
            // from the frame after the playhead on, round the loop: those playback shows; stepped: every
            // second of them first (playback can run, choppy), then those in between
            val every = playEvery
            val order = (1..n).map { (from + it) % n }.filter { it % every == 0 }.let { l ->
                if (stepped) l.filterIndexed { k, _ -> k % 2 == 0 } + l.filterIndexed { k, _ -> k % 2 == 1 } else l
            }
            val next = AtomicInteger(0)
            val workers = aheadRenderers(previewSize(fc.doc))
            watchBuffers(workers, fc)
            coroutineScope {
                for (r in workers) launch {
                    while (isActive && frameCache === fc) {
                        awaitAhead()
                        if (frameCache !== fc) break
                        val k = next.getAndIncrement()
                        if (k >= order.size) break
                        val i = order[k]
                        if (fc.frames.get(i) != null) continue
                        // another worker draws the frame this one repeats
                        if (fc.period < n && !fc.claimed.compareAndSet(i % fc.period, 0, 1)) continue
                        yieldToLive()
                        // (paused, no frame for the screen looks after the memory meanwhile)
                        com.subspace.stickerlab.anim.LayerCache.updateBudget(ctx)
                        val t0 = System.nanoTime()
                        // one thread per renderer at a time, whatever happens to the jobs
                        try {
                            val img = runCatching { behindLive { synchronized(r) { r.render(previewCache, fc.doc, i, n, fc.cam) } }.asImageBitmap() }.getOrNull() ?: continue
                            perfMeter.drawnAhead(System.nanoTime() - t0)
                            fc.put(i, img) { fc.keeps(it, _index.value) }
                        } finally {
                            if (fc.period < n) fc.claimed.set(i % fc.period, 0)
                        }
                    }
                }
            }
        }
    }

    /** Starts or stops measuring for the performance overlay ([perf]). */
    private fun showPerf(on: Boolean) {
        if (!on) { perfJob?.cancel(); perfJob = null; _perf.value = null; return }
        if (perfJob?.isActive == true) return
        perfJob = viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                here()
                val fc = frameCache
                var cached = 0
                if (fc != null) for (i in 0 until fc.frames.length()) if (fc.frames.get(i) != null) cached++
                // earlier documents' frames (undo): read on the main thread, a snapshot is enough here
                val earlier = runCatching { recentCaches.toList() }.getOrDefault(emptyList())
                    .sumOf { r -> (0 until r.frames.length()).count { r.frames.get(it) != null } }
                val doc = _ui.value.doc
                _perf.value = perfMeter.take(cached, doc.output.frames, cached + earlier, previewFrameBytes(previewSize(doc)), Math.round(doc.output.frameMs))
                delay(500)
            }
        }
    }

    /**
     * Runs an ahead worker's [block] at a lower thread priority: with more workers than cores they
     * took the cores from the frame on screen (drawn on [renderThread]) and the screen itself.
     */
    private inline fun <T> behindLive(block: () -> T): T {
        val tid = android.os.Process.myTid()
        val was = android.os.Process.getThreadPriority(tid)
        runCatching { android.os.Process.setThreadPriority(AHEAD_PRIORITY) }
        try { return block() } finally { runCatching { android.os.Process.setThreadPriority(was) } }
    }

    /**
     * Waits while a frame for the screen is being drawn: the GPU draws one frame at a time, so a
     * worker starting a frame now would make the one the user waits for wait as well. Once that one is
     * all with the GPU, the next can be prepared.
     */
    private suspend fun yieldToLive() {
        while (liveRenders.get() > 0 && !GpuFx.liveOnChip) delay(2)
    }

    /**
     * Power save, paused: nothing is filled ahead, but the frame shown still gets its Buffers
     * worked out (only the frames it needs), again after a seek, until playback starts.
     */
    private suspend fun bufferShown(fc: FrameCache) {
        if (!appPrefs.settings.value.powerSave || _playing.value || !com.subspace.stickerlab.anim.Buffers.used(fc.doc)) return
        val r = aheadRenderers(previewSize(fc.doc)).first()
        kotlinx.coroutines.flow.combine(_index, _playing, appPrefs.settings) { i, playing, s -> i.takeIf { !playing && s.powerSave } }
            .takeWhile { it != null && frameCache === fc }
            .collect { at ->
                val i = at ?: return@collect
                here()
                if (i >= fc.frames.length() || fc.frames.get(i) != null) return@collect
                watchBuffers(listOf(r), fc, onlyFirst = true)
                yieldToLive()
                val img = runCatching { behindLive { synchronized(r) { r.render(previewCache, fc.doc, i, fc.frames.length(), fc.cam) } }.asImageBitmap() }.getOrNull() ?: return@collect
                fc.put(i, img) { fc.keeps(it, _index.value) }
            }
    }

    /**
     * [workers]' Buffer passes show how far they are, and stop once what is shown has other buffers
     * than [fc]'s (an edit; not nodes only moved about).
     */
    private fun watchBuffers(workers: List<FrameRenderer>, fc: FrameCache, onlyFirst: Boolean = false) {
        var seen: FrameCache = fc
        var same = true
        val wanted = {
            val now = frameCache
            if (now !== seen) {
                seen = now ?: fc
                same = now != null && com.subspace.stickerlab.anim.Buffers.picture(now.doc) == com.subspace.stickerlab.anim.Buffers.picture(fc.doc)
            }
            same && now != null
        }
        val watch = com.subspace.stickerlab.anim.Buffers.Watch(wanted, { _buffering.value = it }, first = { _index.value }, ready = { draftReady = it }, onlyFirst = onlyFirst)
        for (r in workers) r.buffersWatch = watch
    }

    /**
     * Loops too long to keep whole: the workers keep the [FrameCache.window] frames after the
     * playhead rendered, nearest first, as long as [fc] is shown. Playback then only picks up
     * finished frames instead of waiting for each one to be drawn; when the window is full they
     * wait for the playhead to move. Shorter loops too with their own [window], as long as [go].
     */
    private suspend fun fillWindow(fc: FrameCache, window: Int = fc.window, go: () -> Boolean = { true }) = coroutineScope {
        val n = fc.n
        val workers = aheadRenderers(previewSize(fc.doc))
        watchBuffers(workers, fc)
        for (r in workers) launch {
            while (isActive && frameCache === fc && go()) {
                awaitAhead()
                if (frameCache !== fc) break
                val at = _index.value
                var i = -1
                for (k in 1..window) {
                    val j = (at + k) % n
                    if (j % playEvery == 0 && fc.frames.get(j) == null && fc.claimed.compareAndSet(j, 0, 1)) { i = j; break }
                }
                if (i < 0) {
                    withTimeoutOrNull(250) { _index.first { it != at } }
                    continue
                }
                try {
                    yieldToLive()
                    val t0 = System.nanoTime()
                    val img = runCatching { behindLive { synchronized(r) { r.render(previewCache, fc.doc, i, n, fc.cam) } }.asImageBitmap() }.getOrNull()
                    if (img != null) perfMeter.drawnAhead(System.nanoTime() - t0)
                    if (img != null && frameCache === fc && fc.keeps(i, _index.value)) fc.put(i, img) { fc.keeps(it, _index.value) }
                } finally {
                    fc.claimed.set(i, 0)
                }
            }
        }
    }

    /**
     * Marks [o] (frame 0..1) as they sit over the camera's picture: each through the camera's view
     * of what it marks ([SceneEval.filmedView]: with a field of view nearer elements move more).
     * The selected element's marks with its view, anchors with their element's, the rest (empties,
     * anchors on no element) with the camera's plain view.
     */
    private fun filmed(o: Overlay, doc: AnimDoc, u: EditorUi, ev: SceneEval): Overlay {
        val s = previewSize(doc).toFloat()
        if (ev.cameraView == null && ev.cameraFov <= 0f) return o
        fun mapper(m: android.graphics.Matrix?): (Pair<Float, Float>) -> Pair<Float, Float> = { (x, y) ->
            if (m == null) x to y else floatArrayOf(x * s, y * s).also { m.mapPoints(it) }.let { it[0] / s to it[1] / s }
        }
        val sel = mapper(ev.filmedView(u.selectedId))
        val plain = mapper(ev.cameraView)
        fun AnchorMark.by(f: (Pair<Float, Float>) -> Pair<Float, Float>) = f(x to y).let { (a, b) -> copy(x = a, y = b) }
        return o.copy(
            anchors = o.anchors.map { a -> a.by(mapper(ev.filmedView(doc.anchor(a.id)?.elementId))) },
            selection = o.selection.map(sel),
            selectionCenter = o.selectionCenter?.let(sel),
            emitter = o.emitter?.let { e ->
                // (a small step each way: through the camera a long one would not be straight)
                val c = sel(e.center); fun way(v: Pair<Float, Float>) = sel(e.center.first + v.first * 0.05f to e.center.second + v.second * 0.05f).let { (it.first - c.first) * 20f to (it.second - c.second) * 20f }
                e.copy(center = c, ax = way(e.ax), ay = way(e.ay))
            },
            box = o.box?.let { b -> BoxMark(b.corners.map(sel), sel(b.center)) },
            pivots = o.pivots.map { it.by(sel) },
            empties = o.empties.map { e ->
                val (x, y) = plain(e.x to e.y); val (ax, ay) = plain(e.ax to e.ay); val (bx, by) = plain(e.bx to e.by)
                EmptyMark(x, y, ax, ay, bx, by, e.selected)
            },
            parentLine = o.parentLine.map(sel),
            pathLine = o.pathLine.map(sel),
            handleLines = o.handleLines.map { (a, b) -> sel(a) to sel(b) },
            fieldLines = o.fieldLines.map { it.map(sel) },
            noise = o.noise.map { n -> NoiseMark(n.calm.map(sel), n.real.map(sel), sel(n.calmNow), sel(n.realNow)) },
            // the bones as the camera shows them (the bone tool itself works without it)
            boneSystem = o.boneSystem?.let { r ->
                r.copy(
                    joints = r.joints.map { j -> sel(j.x to j.y).let { (x, y) -> j.copy(x = x, y = y) } },
                    bones = r.bones.map { b ->
                        val (ax, ay) = sel(b.x1 to b.y1); val (bx, by) = sel(b.x2 to b.y2)
                        // a limit's wedge turns and grows with its bone
                        fun dir(x: Float, y: Float) = Math.toDegrees(kotlin.math.atan2(y.toDouble(), x.toDouble())).toFloat()
                        val was = kotlin.math.hypot(b.x2 - b.x1, b.y2 - b.y1).coerceAtLeast(1e-6f)
                        val arc = b.arc?.let { it.copy(cx = ax, cy = ay, r = it.r * kotlin.math.hypot(bx - ax, by - ay) / was, start = it.start + dir(bx - ax, by - ay) - dir(b.x2 - b.x1, b.y2 - b.y1)) }
                        b.copy(x1 = ax, y1 = ay, x2 = bx, y2 = by, arc = arc)
                    },
                )
            },
        )
    }

    /** The element whose marks a placing [p] moves (its camera view maps the finger back, see [unfilm]). */
    private fun placingElement(p: Placing, doc: AnimDoc): String? = when (p.kind) {
        Placing.Kind.ANCHOR -> doc.anchor(p.id)?.elementId
        Placing.Kind.EFFECT_ANCHOR -> Props.elementOf(p.id)
        Placing.Kind.PATH_POINT, Placing.Kind.PATH_HANDLE -> p.id.substringBefore('#')
        Placing.Kind.FIELD -> p.id.substringBefore('/')
        else -> p.id.removePrefix("pivot:").takeIf { doc.element(it) != null } ?: _ui.value.selectedId
    }

    /** A finger at [nx], [ny] on the camera's picture (frame 0..1), back in the frame where [elementId] is (camera view on). */
    private fun unfilm(nx: Float, ny: Float, elementId: String?): Pair<Float, Float> {
        val u = _ui.value
        if (!u.cameraView) return nx to ny
        val d = u.doc
        val s = previewSize(d).toFloat()
        val v = currentEval(d).filmedView(elementId) ?: return nx to ny
        val pt = floatArrayOf(nx * s, ny * s)
        com.subspace.stickerlab.anim.MatrixMath.inverse(v).mapPoints(pt)
        return pt[0] / s to pt[1] / s
    }

    private fun overlayAt(doc: AnimDoc, i: Int, u: EditorUi, showAnchors: Boolean): Overlay =
        overlayBase(doc, i, u, showAnchors).copy(boneSystem = boneMarks(doc, i, u))

    /** The bone system of the bone tool's element (or, faint, of the selected one) at frame [i]. */
    /** The angle limit (0..1) of [el]'s Bend / Jiggle effect; null = limits off (or no such effect). */
    fun boneLimit(el: Element?): Float? = el?.mods?.firstOrNull { it.on && it.type == com.subspace.stickerlab.data.EffectType.BEND && it.p("limits") > 0.5f }
        ?.let { it.p("limit") / 100f }

    private fun boneMarks(doc: AnimDoc, i: Int, u: EditorUi): BoneMarks? {
        val tool = u.boneTool
        val el = doc.element(tool?.elementId ?: u.selectedId) ?: return null
        if (el.boneSystem.joints.isEmpty() && tool == null) return null
        val size = previewSize(doc)
        val ev = FrameRenderer.eval(doc, i / doc.output.frames.coerceAtLeast(1).toFloat(), size, previewCache)
        val w = ev.state(el.id)?.world ?: return null
        val s = size.toFloat()
        // the bones as the Bend / Jiggle swings them at this frame (so they move with the picture)
        val pose = ev.boneNow(el.id)
        fun at(j: Joint) = (pose?.joint(j.id, j.x * s, j.y * s) ?: android.graphics.PointF(j.x * s, j.y * s))
            .let { MatrixMath.map(w, it.x, it.y) }.let { it.x / s to it.y / s }
        val joints = el.boneSystem.joints.associate { it.id to at(it) }
        // limits: a wedge at each bone's root joint, as far as it may turn each way
        val arcs = HashMap<String, LimitArc>()
        boneLimit(el)?.let { pct ->
            val tree = el.boneSystem.tree()
            val lims = com.subspace.stickerlab.anim.Jiggle.limits(tree, pct)
            tree.forEachIndexed { k, tb ->
                val f = joints[tb.from.id] ?: return@forEachIndexed
                val t = joints[tb.to.id] ?: return@forEachIndexed
                val dir = Math.toDegrees(kotlin.math.atan2((t.second - f.second).toDouble(), (t.first - f.first).toDouble())).toFloat()
                val len = kotlin.math.sqrt(dist2(f, t))
                val (neg, pos) = lims[k]
                arcs[tb.bone.id] = LimitArc(f.first, f.second, dir - neg, neg + pos, len * 0.45f, tb.bone.limit ?: pct, tb.bone.limit != null)
            }
        }
        val weightMode = tool?.mode == BoneMode.WEIGHT
        val animMode = tool?.mode == BoneMode.ANIMATE
        val picked = when {
            tool == null -> u.selectedBone
            weightMode -> el.boneSystem.carrier(tool.weightBone)
            else -> tool.selectedBone ?: u.selectedBone
        }
        // Wire › Cut: the ones the line crosses so far
        val going = if (tool?.mode == BoneMode.CUT && !tool.connect) crossedBones(boneLoop, el.boneSystem, joints) else emptySet()
        // a bone's root is the joint nearer its tree's root (the gradient runs from root to tip)
        val rootOf = el.boneSystem.tree().associate { it.bone.id to it.from.id }
        return BoneMarks(
            joints = el.boneSystem.joints.map { j -> joints.getValue(j.id).let { (x, y) -> JointMark(j.id, x, y, j.id == tool?.selectedJoint) } },
            bones = el.boneSystem.bones.mapNotNull { b ->
                val (ja, jb) = if (rootOf[b.id] == b.b) b.b to b.a else b.a to b.b
                val a = joints[ja] ?: return@mapNotNull null
                val c = joints[jb] ?: return@mapNotNull null
                BoneMark(
                    a.first, a.second, c.first, c.second, b.stiffness, b.spring, arcs[b.id],
                    selected = if (tool?.picksBones == true) b.id in tool.bones else b.id == picked && (tool == null || weightMode || animMode),
                    strong = tool?.picksBones == true && tool.multi,
                    stretch = b.stretch,
                    squish = b.squishNow,
                    plain = b.weightless,
                    color = if (weightMode || animMode || tool?.mode == BoneMode.PARTS || tool?.mode == BoneMode.SPLIT || tool?.showPull == true) el.boneSystem.colorOf(b.id) else if (b.id in going) 0xFFFF5252.toInt() else null,
                    label = if (appPrefs.settings.value.boneAllNames || (b.showName && b.id == picked)) el.boneSystem.nameOf(b) else null,
                    id = b.id,
                )
            },
            editing = tool != null,
            lasso = tool?.lassoPoints?.ifEmpty { null } ?: boneLoop,
            lassoCorners = !tool?.lassoPoints.isNullOrEmpty(),
            cutting = tool?.mode == BoneMode.SPLIT || (tool?.mode == BoneMode.CUT && !tool.connect),
            cuts = if (tool == null || animMode) emptyList() else ev.state(el.id)?.world?.let { w ->
                el.boneSystem.cuts.map { c -> c.points.map { (x, y) -> MatrixMath.map(w, x * size, y * size).let { it.x / size to it.y / size } } to (tool.mode == BoneMode.SPLIT && c.id == tool.selectedCut) }
            }.orEmpty(),
            lassoColor = if (tool?.mode != BoneMode.PARTS) null else when {
                tool.areaDraw == AreaDraw.REMOVE -> 0xFFFF5252.toInt()
                tool.areaDraw == AreaDraw.ADD -> el.boneSystem.parts.firstOrNull { it.id == tool.part }?.color
                else -> null
            },
            finger = boneFinger?.takeIf { tool?.lasso != true && (tool?.mode == BoneMode.BRUSH || weightMode) },
            radius = if (tool?.mode == BoneMode.BRUSH || weightMode) tool!!.radius else HIT * 0.6f,
            mode = tool?.mode ?: BoneMode.BONES,
            limitsStrong = tool != null && ((tool.mode == BoneMode.BRUSH && (tool.channel == BrushChannel.LIMIT || BrushChannel.LIMIT in tool.moreChannels)) || tool.mode == BoneMode.WIRE),
            link = if (tool?.mode == BoneMode.CUT && tool.connect) {
                val from = (boneLinkFrom ?: tool.selectedJoint.takeIf { bonePendingTap })?.let { joints[it] }
                val to = boneFinger ?: from
                if (from != null && to != null) from to to else null
            } else null,
            ghost = if (tool != null) ghost(ev.state(el.id), size) else null,
            weights = when {
                weightMode && el.boneSystem.weightsOn -> weightGhost(el, ev.state(el.id), el.boneSystem.weights)
                // what each bone carries, as it is worked out
                tool?.mode == BoneMode.PARTS || tool?.mode == BoneMode.SPLIT || tool?.showPull == true -> ev.state(el.id)?.let { st -> weightGhost(el, st, com.subspace.stickerlab.anim.BoneSkin.shares(st, size.toFloat(), always = true)?.map, painting = false) }
                else -> null
            },
            netPart = tool?.netPart,
            net = if (tool?.mode == BoneMode.GRID || tool?.mode == BoneMode.PARTS || tool?.mode == BoneMode.WIRE) ev.state(el.id)?.let { net(ev, it, size.toFloat(), u) } else null,
            curve = tool?.let { t -> curveOf(t, el.boneSystem) }?.let { part -> ev.state(el.id)?.world?.let { w ->
                fun at(x: Float, y: Float) = MatrixMath.map(w, x * size, y * size).let { it.x / size to it.y / size }
                part.lines.flatMapIndexed { li, l -> l.curvePoints().mapIndexed { i, c ->
                    val a = at(c.x, c.y); val b = at(c.inX, c.inY); val o = at(c.outX, c.outY)
                    CurveMark(li, i, com.subspace.stickerlab.anim.CurvePoint(a.first, a.second, b.first, b.second, o.first, o.second), tool.curvePoint == li to i)
                } }
            } }.orEmpty(),
            parts = if (tool?.mode != BoneMode.PARTS) emptyList() else ev.state(el.id)?.world?.let { w ->
                el.boneSystem.parts.map { p -> 
                    AreaMark(p.lines.map { l -> l.points.map { (x, y) -> MatrixMath.map(w, x * size, y * size).let { it.x / size to it.y / size } } to l.add }, p.color, p.id in tool.parts, tool.multi)
                }
            }.orEmpty(),
        )
    }

    /** The net of [st]'s Grid physics where it is now; null = it has none. */
    private fun net(ev: SceneEval, st: com.subspace.stickerlab.anim.ElementState, s: Float, u: EditorUi): NetMark? {
        // (locked, the bones are off in the picture: the settings are the project's)
        val m = u.doc.element(st.el.id)?.mods?.firstOrNull { it.type == EffectType.BEND } ?: return null
        val g = com.subspace.stickerlab.anim.GridPhysics.model(st, m, com.subspace.stickerlab.anim.BoneSkin.plan(st, s), s) ?: return null
        val at = FloatArray(g.n * 2) { i -> if (i % 2 == 0) (g.x0 + i / 2 % g.nx * g.cw) * s else (g.y0 + i / 2 / g.nx * g.ch) * s }
        for (i in 0 until g.n) if (g.cover[i]) ev.onBone(st.el.id, at[i * 2], at[i * 2 + 1])?.let { at[i * 2] = it.x; at[i * 2 + 1] = it.y }
        st.world.mapPoints(at)
        val lines = ArrayList<Float>(); val hold = ArrayList<Float>(); val skin = ArrayList<Float>()
        g.shown { i, j, h ->
            lines += at[i * 2] / s; lines += at[i * 2 + 1] / s; lines += at[j * 2] / s; lines += at[j * 2 + 1] / s
            hold += h.coerceAtMost(1f); skin += minOf(g.firm[i], g.firm[j])
        }
        // (a fine net: every other point, they would run into each other)
        val some = if (g.still) emptyList() else (0 until g.n).filter { g.solid[it] && (g.nx <= 30 || (it % g.nx + it / g.nx) % 2 == 0) }
        val plan = com.subspace.stickerlab.anim.BoneSkin.plan(st, s)
        val pull = HashMap<String, Float>()
        for (b in 0 until g.nb) { val id = plan.of(b); pull[id] = maxOf(pull[id] ?: 0f, g.bones[b * com.subspace.stickerlab.anim.GridModel.BONE + 8]) }
        return NetMark(
            lines.toFloatArray(), hold.toFloatArray(), skin.toFloatArray(), FloatArray(some.size * 2) { at[some[it / 2] * 2 + it % 2] / s },
            FloatArray(some.size) { g.give[some[it]] }, FloatArray(some.size) { g.swing[some[it]] }, st.world.mapRadius(g.cw), pull,
        )
    }

    /** The element with the bones's picture and where it is in the frame, for drawing it outside the frame. */
    private fun ghost(st: com.subspace.stickerlab.anim.ElementState?, size: Int): BoneGhost? {
        val p = st?.picture?.bitmap ?: return null
        val content = st.content ?: return null
        if (p.isRecycled) return null
        if (ghostOf !== p || ghostImage == null) {
            // a copy at most 512 px: drawn faint, it need not be sharp
            val k = (512f / maxOf(p.width, p.height)).coerceAtMost(1f)
            val copy = runCatching {
                android.graphics.Bitmap.createScaledBitmap(p, (p.width * k).toInt().coerceAtLeast(1), (p.height * k).toInt().coerceAtLeast(1), true)
                    .let { if (it === p) p.copy(android.graphics.Bitmap.Config.ARGB_8888, false) else it }
            }.getOrNull() ?: return null
            ghostOf = p; ghostImage = copy.asImageBitmap() to k
        }
        val (img, k) = ghostImage ?: return null
        val m = android.graphics.Matrix().apply { setScale(1f / k, 1f / k); postConcat(content); postScale(1f / size, 1f / size) }
        return BoneGhost(img, FloatArray(9).also { m.getValues(it) })
    }

    /** The scene at frame [i] of [doc], as the overlay measures it. */
    private fun evalFor(doc: AnimDoc, i: Int): SceneEval =
        FrameRenderer.eval(doc, i / doc.output.frames.coerceAtLeast(1).toFloat(), previewSize(doc), previewCache)

    private fun overlayBase(doc: AnimDoc, i: Int, u: EditorUi, showAnchors: Boolean, ev: SceneEval = evalFor(doc, i)): Overlay {
        val size = previewSize(doc)
        val s = size.toFloat()
        val sel = u.selected
        val corners = sel?.let { el ->
            if (el.kind == ElementKind.GROUP || el.kind == ElementKind.FX_BUNDLE || el.kind == ElementKind.FAKE_MOTION || el.kind.acts) return@let emptyList<Pair<Float, Float>>()
            if (el.kind.folderLike) {
                // a folder: the box around everything inside it
                val r = android.graphics.RectF()
                doc.elements.filter { it.id != el.id && it.kind.draws && doc.isInside(it.id, el.id) && doc.shown(it) }
                    .forEach { e -> ev.state(e.id)?.let { r.union(ev.bounds(it)) } }
                return@let if (r.isEmpty) emptyList() else listOf(r.left to r.top, r.right to r.top, r.right to r.bottom, r.left to r.bottom).map { (x, y) -> x / s to y / s }
            }
            val st = ev.state(el.id) ?: return@let emptyList<Pair<Float, Float>>()
            val hw = if (st.hw > 0f) st.hw else s * 0.04f; val hh = if (st.hh > 0f) st.hh else s * 0.04f
            listOf(-hw to -hh, hw to -hh, hw to hh, -hw to hh).map { (x, y) -> MatrixMath.map(st.world, x, y).let { it.x / s to it.y / s } }
        }.orEmpty()
        val center = sel?.takeIf { it.kind.hasSpace }?.let { ev.center(it.id) }?.let { it.x / s to it.y / s }
        val axis = s * 0.06f
        val empties = doc.elements.filter { (it.kind == ElementKind.GROUP || it.kind == ElementKind.FX_BUNDLE || it.kind == ElementKind.FAKE_MOTION || it.kind.acts) && doc.shown(it) }.mapNotNull { e ->
            val st = ev.state(e.id) ?: return@mapNotNull null
            // a Fake motion container's cross shows the motion its content feels
            val wm = if (e.kind == ElementKind.FAKE_MOTION) st.felt else st.world
            val o = MatrixMath.map(wm, 0f, 0f)
            val a = MatrixMath.map(wm, axis, 0f); val b = MatrixMath.map(wm, 0f, axis)
            EmptyMark(o.x / s, o.y / s, a.x / s, a.y / s, b.x / s, b.y / s, e.id == sel?.id)
        }
        val parentLine = sel?.takeIf { it.kind.hasSpace }?.let { el ->
            val sp = doc.spaceParent(el) ?: return@let null
            val a = ev.center(sp.id) ?: return@let null
            val b = ev.center(el.id) ?: return@let null
            listOf(a.x / s to a.y / s, b.x / s to b.y / s)
        }.orEmpty()
        // the selected element's path points
        val pathMarks = sel?.takeIf { it.motion.path.on }?.let { el ->
            el.motion.path.points.mapIndexed { i, pt ->
                val w = ev.parentToFrame(el, el.transform.x + pt.x, el.transform.y + pt.y)
                val id = "${el.id}#$i"
                AnchorMark(id, "P${i + 1}", w.x / s, w.y / s, 0xFFFFB300.toInt(), u.placing?.id == id)
            }
        }.orEmpty()
        val pivotMark = sel?.takeIf { it.pivot.on }?.let { el ->
            val w = ev.state(el.id)?.world ?: return@let null
            val p = MatrixMath.map(w, el.pivot.x * s, el.pivot.y * s)
            AnchorMark("pivot:${el.id}", "Anchor", p.x / s, p.y / s, 0xFF00E676.toInt(), u.placing?.kind == Placing.Kind.PIVOT)
        }
        // the path as drawn, and its handles (explicit ones, or the automatic ones while curved)
        var pathLine = emptyList<Pair<Float, Float>>()
        val handleLines = ArrayList<Pair<Pair<Float, Float>, Pair<Float, Float>>>()
        val handleMarks = ArrayList<AnchorMark>()
        sel?.takeIf { it.motion.path.on && it.motion.path.points.size >= 2 }?.let { el ->
            val tr = el.transform
            fun f(x: Float, y: Float) = ev.parentToFrame(el, tr.x + x, tr.y + y).let { it.x / s to it.y / s }
            pathLine = com.subspace.stickerlab.anim.SpecialMotion.outline(el.motion.path).map { (x, y) -> f(x, y) }
            if (el.motion.path.curved) el.motion.path.points.forEachIndexed { i, pt ->
                if (pt.hx == 0f && pt.hy == 0f) return@forEachIndexed
                val a = f(pt.x, pt.y); val h = f(pt.x + pt.hx, pt.y + pt.hy); val h2 = f(pt.x - pt.hx, pt.y - pt.hy)
                handleLines += h2 to h
                val id = "${el.id}#$i"
                handleMarks += AnchorMark("h:$id", "", h.first, h.second, 0xFF00E5FF.toInt(), u.placing?.kind == Placing.Kind.PATH_HANDLE && u.placing?.id == id)
                if (a == h) handleLines.removeAt(handleLines.lastIndex)
            }
        }
        // the force fields of the selected element (cyan): where they sit
        val fieldMarks = sel?.forceFields?.filter { it.on }?.mapNotNull { f ->
            val w = ev.state(sel.id)?.world ?: return@mapNotNull null
            val p = MatrixMath.map(w, f.x * s, f.y * s)
            val id = "${sel.id}/${f.id}"
            AnchorMark("ff:$id", com.subspace.stickerlab.data.ForceFields.KINDS.getOrElse(f.kind) { "Field" }, p.x / s, p.y / s, 0xFF26C6DA.toInt(), u.placing?.kind == Placing.Kind.FIELD && u.placing.id == id)
        }.orEmpty()
        // how far they reach (a ring), and the way a Wind blows (a line from its center)
        val fieldRings = sel?.forceFields?.filter { it.on }?.flatMap { f ->
            val w = ev.state(sel.id)?.world ?: return@flatMap emptyList()
            fun at(a: Double, r: Float) = MatrixMath.map(w, (f.x + kotlin.math.cos(a).toFloat() * r) * s, (f.y + kotlin.math.sin(a).toFloat() * r) * s).let { it.x / s to it.y / s }
            val ring = (0..48).map { at(it * Math.PI / 24, f.radius) }
            if (f.kind != com.subspace.stickerlab.data.ForceFields.WIND) return@flatMap listOf(ring)
            val a = Math.toRadians(f.angle.toDouble())
            val l = 0.16f
            listOf(ring, listOf(at(a, 0f), at(a, l), at(a + 0.25, l * 0.75f), at(a, l), at(a - 0.25, l * 0.75f)))
        }.orEmpty() + sel?.takeIf { it.kind == ElementKind.COLLIDER }?.let { c ->
            // a Collider's outline
            ev.state(c.id)?.world?.let { w -> listOf(c.collider.outline().map { (x, y) -> MatrixMath.map(w, x * s, y * s).let { it.x / s to it.y / s } }) }
        }.orEmpty()
        val emitter = sel?.takeIf { it.kind == ElementKind.PARTICLES }?.let { el ->
            val w = ev.state(el.id)?.world ?: return@let null
            fun at(x: Float, y: Float) = MatrixMath.map(w, x * s, y * s).let { it.x / s to it.y / s }
            val c = at(0f, 0f)
            EmitterMark.of(el, c, at(1f, 0f).let { it.first - c.first to it.second - c.second }, at(0f, 1f).let { it.first - c.first to it.second - c.second }, EmitterMark.skinOf(el, com.subspace.stickerlab.anim.EmitterPictures.of(ev, ev.state(el.id)!!), s))
        }
        val noise = sel?.takeIf { it.kind == ElementKind.PARTICLES && it.visible && appPrefs.settings.value.noiseOverlay }?.let { el ->
            fun f(p: android.graphics.PointF) = p.x / s to p.y / s
            com.subspace.stickerlab.anim.NoiseView.of(ev, el.id, { tb -> FrameRenderer.eval(doc, tb, size, previewCache) }).map { n -> NoiseMark(n.calm.map(::f), n.real.map(::f), f(n.calmNow), f(n.realNow)) }
        }.orEmpty()
        val ownMarks = pathMarks + handleMarks + listOfNotNull(pivotMark) + fieldMarks
        val box = transformed(u)?.let { el ->
            val w = ev.state(el.id)?.world ?: return@let null
            // (an Empty has no size: a box around its cross)
            val k = axis * 1.35f
            val c4 = corners.takeIf { it.size == 4 } ?: listOf(-k to -k, k to -k, k to k, -k to k).map { (x, y) -> MatrixMath.map(w, x, y).let { it.x / s to it.y / s } }
            BoxMark(c4, pivotMark?.let { it.x to it.y } ?: center ?: MatrixMath.map(w, 0f, 0f).let { it.x / s to it.y / s })
        }
        if (!showAnchors) return Overlay(selection = corners, selectionCenter = center, box = box, emitter = emitter, noise = noise, pivots = ownMarks, empties = empties, parentLine = parentLine, pathLine = pathLine, handleLines = handleLines, fieldLines = fieldRings)
        val marks = doc.anchors.mapNotNull { a ->
            ev.anchorWorld(a.id)?.let { AnchorMark(a.id, a.name, it.x / s, it.y / s, a.colorArgb, a.id == u.selectedAnchorId) }
        }
        val pivots = sel?.let { el ->
            val refs = el.motion.all().filter { it.second.on && it.second.anchor.mode == AnchorMode.CUSTOM }
                .map { (n, fx) -> Props.motionAnchor(el.id, n) to fx.anchor } +
                el.mods.filter { it.on && it.anchor.mode == AnchorMode.CUSTOM }.map { Props.modAnchor(el.id, it.id) to it.anchor }
            refs.mapNotNull { (path, ref) ->
                ev.refWorld(el, ref)?.let { AnchorMark(path, Props.label(doc, path).substringAfter("› ").substringBeforeLast(" › Anchor"), it.x / s, it.y / s, 0xFF00B0FF.toInt(), u.placing?.id == path) }
            }
        }.orEmpty()
        return Overlay(marks, corners, center, box, pivots = pivots + ownMarks, empties = empties, parentLine = parentLine, pathLine = pathLine, handleLines = handleLines, fieldLines = fieldRings, emitter = emitter, noise = noise)
    }

    // ---- preset thumbnails ----------------------------------------------------------------

    /** Animated thumbnails of [prefabs] with the selected image (each built once). */
    fun requestThumbs(prefabs: List<Prefab>) {
        if (prefabs.all { it.id in _thumbs.value }) return
        thumbJob?.cancel()
        thumbJob = viewModelScope.launch(Dispatchers.Default) {
            val r = FrameRenderer(THUMB)
            val ids = prefabs.map { it.id }.toSet()
            val have = _thumbs.value.filterKeys { it in ids }.toMutableMap()
            val u = _ui.value
            val sel = u.selected?.takeIf { it.isImage && !it.placeholder } ?: u.doc.elements.firstOrNull { it.isImage && !it.placeholder }
            // the selected image alone, centered
            val single = AnimDoc(
                version = 2, output = u.doc.output,
                elements = listOfNotNull(sel?.copy(parentId = null, mods = emptyList(), motion = com.subspace.stickerlab.data.MotionSettings(), transform = sel.transform.copy(x = 0.5f, y = 0.5f, size = 0.72f, scale = 1f, rotation = 0f, opacity = 1f))),
            )
            val src = ImageCache({ previews }) { el -> ceil(THUMB * el.transform.size * 1.3f).toInt() }
            for (p in prefabs) {
                if (p.id in have) continue
                here()
                kotlinx.coroutines.yield()
                val doc = runCatching {
                    when (p.kind) {
                        PrefabKind.FX_BUNDLE, PrefabKind.SCENE, PrefabKind.BACKDROP, PrefabKind.NODES -> Prefabs.instantiate(single, p, sel?.id, sel?.image).first
                        else -> Prefabs.instantiate(AnimDoc(version = 2, output = u.doc.output), p, null, sel?.image).first
                    }
                }.getOrNull() ?: continue
                have[p.id] = com.subspace.stickerlab.anim.FrameStrip.of(List(THUMB_FRAMES) { i -> r.render(src, doc, i, THUMB_FRAMES) }) ?: continue
                _thumbs.value = have.toMap()
            }
        }
    }

    /**
     * Renders a short loop of each effect type on the selected image (alone, centered), for the
     * add-effect menu. Effects that need movement (trails, blur, jiggle…) get a gentle hover.
     */
    fun requestEffectThumbs() {
        val u = _ui.value
        val sel = u.selected?.takeIf { it.isImage && !it.placeholder } ?: u.doc.elements.firstOrNull { it.isImage && !it.placeholder }
        val cachedOnly = cachedEffectsOnly
        val px = appPrefs.settings.value.livePreview
        val nf = THUMB_FRAMES / appPrefs.settings.value.previewDivisor
        val key = (if (cachedOnly) "cached" else "${sel?.image}/${sel?.id}") + "@$px/$nf"
        if (key == effectThumbKey && effectLive.size == EffectType.entries.size) return
        val sp = com.subspace.stickerlab.anim.StylePreviews
        /** Shown from the cache (drawn once on the logo if missing), never on the image. */
        fun fixed(t: EffectType) = cachedOnly || sp.needsNoImage(t)
        val fresh = key != effectThumbKey
        // text effects and backgrounds look the same on any image: their previews stay
        if (fresh) effectLive.removeAll { !sp.needsNoImage(it) }
        effectThumbKey = key
        effectThumbJob?.cancel()
        effectThumbJob = viewModelScope.launch(Dispatchers.Default) {
            // at once: the cached previews (on the logo), replaced one by one below
            if (fresh) _effectThumbs.value = sp.cachedEffects(ctx) + _effectThumbs.value.filterKeys { it in effectLive }
            val r = FrameRenderer(px)
            val have = _effectThumbs.value.toMutableMap()
            var shown = System.nanoTime()
            // a cached image-free preview is final: never drawn again
            for (type in EffectType.entries) if (fixed(type) && type in have) effectLive += type
            val base = sel?.let { sp.effectBase(it) }
            val src = ImageCache({ previews }) { el -> ceil(px * el.transform.size * 1.3f).toInt() }
            // the image-free ones first (from the cache, or drawn once and kept), then the rest on the image
            for (type in EffectType.entries.sortedBy { !fixed(it) }) {
                if (type in effectLive) continue
                here()
                kotlinx.coroutines.yield()
                val frames = if (fixed(type)) {
                    sp.fixedEffect(ctx, type)
                } else {
                    // no image: the logo previews stay
                    val el = base?.let { sp.effectElement(it, type) } ?: continue
                    val doc = AnimDoc(version = 2, output = u.doc.output, elements = listOf(el))
                    runCatching { com.subspace.stickerlab.anim.FrameStrip.of(List(nf) { i -> r.render(src, doc, i, nf) }) }.getOrNull()
                } ?: continue
                have[type] = frames
                effectLive += type
                // the map has one entry per effect type: a copy for each preview was a lot of garbage
                val now = System.nanoTime()
                if (now - shown > THUMB_PUBLISH_NS) { _effectThumbs.value = have.toMap(); shown = now }
            }
            _effectThumbs.value = have.toMap()
        }
    }

    /**
     * Lets go of the add-effect and add-motion menus' previews (one strip per effect type: some
     * 200 MB). They come back from the disk cache when a menu opens again.
     */
    fun releaseMenuThumbs() {
        effectThumbJob?.cancel(); effectThumbKey = null; effectLive.clear(); _effectThumbs.value = emptyMap()
        motionThumbJob?.cancel(); motionThumbKey = null; motionLive.clear(); _motionThumbs.value = emptyMap()
    }

    // ---- node previews (the pictures over the node editor's cards) --------------------------

    private val _nodeThumbs = MutableStateFlow(NodeThumbView())
    /** The node editor's pictures of the Node effect open in it (Settings › Performance › Node previews). */
    val nodeThumbs: StateFlow<NodeThumbView> = _nodeThumbs.asStateFlow()
    private var nodeThumbJob: Job? = null
    private var nodeWatchJob: Job? = null
    /** What the pictures are of: (element, effect, selected node); null = the node editor is closed. */
    private var nodeThumbArgs: Triple<String, String, String?>? = null
    /** The frame the stills show: the playhead where it was last paused (playing does not redraw them). */
    private var nodeStillFrame = 0
    private val nodeStillKeys = java.util.concurrent.ConcurrentHashMap<String, Int>()
    @Volatile private var nodeLiveKey: Int? = null
    private var nodeStillRenderer: FrameRenderer? = null
    private var nodeLiveRenderer: FrameRenderer? = null

    /**
     * Draws the node editor's pictures of Node effect [modId] on [elId]: a small still of every
     * node at the paused frame, and of [selected] a bigger one (a loop when set). Only pictures
     * whose node or anything before it changed are drawn again ([com.subspace.stickerlab.anim.NodeThumbs.signature]).
     */
    fun requestNodeThumbs(elId: String, modId: String, selected: String?) {
        val s = appPrefs.settings.value
        if (nodeThumbArgs?.let { it.first != elId || it.second != modId } == true) clearNodeThumbs()
        nodeThumbArgs = Triple(elId, modId, selected)
        watchNodeThumbs()
        if (!s.nodePreviews) { nodeThumbJob?.cancel(); if (_nodeThumbs.value.stills.isNotEmpty() || _nodeThumbs.value.live != null) clearNodeThumbs(); return }
        if (!_playing.value) nodeStillFrame = _index.value
        val frame0 = nodeStillFrame
        val px = s.nodePx
        val selPx = s.nodeSelPx
        val animate = s.nodeAnimateSelected && !s.powerSave
        val nf = (THUMB_FRAMES / s.previewDivisor).coerceAtLeast(1)
        val doc = _ui.value.doc
        val prev = nodeThumbJob
        nodeThumbJob = viewModelScope.launch(Dispatchers.Default) {
            prev?.cancelAndJoin()
            // a slider being dragged: wait for a short pause
            delay(120)
            val nt = com.subspace.stickerlab.anim.NodeThumbs
            val m = doc.element(elId)?.mods?.firstOrNull { it.id == modId } ?: return@launch
            val g = m.graph ?: com.subspace.stickerlab.data.NodeDefaults.graph
            val ids = g.nodes.filter { nt.shows(it.type) }.map { it.id }
            val version = imagesVersion
            val base = nt.baseKey(doc, elId, modId) * 31 + version
            val frames = doc.output.frames.coerceAtLeast(1)
            val frame = frame0.mod(frames)
            val src = ImageCache({ previews }) { el -> ceil(selPx * el.transform.size * 1.3f).toInt() }
            val sel = selected?.takeIf { it in ids }

            // the selected node's bigger picture first: it is the one being looked at
            var live = _nodeThumbs.value.live?.takeIf { it.first == sel }
            if (sel == null) live = null
            else {
                val key = listOf(nt.signature(m, sel), base, selPx, if (animate) -nf else frame, frames).hashCode()
                if (key != nodeLiveKey || live == null) {
                    val d = nt.doc(doc, elId, modId, sel)
                    val r = nodeLiveRenderer?.takeIf { it.size == selPx } ?: FrameRenderer(selPx).also { nodeLiveRenderer = it }
                    val strip = d?.let {
                        runCatching {
                            if (animate) com.subspace.stickerlab.anim.FrameStrip.of(List(nf) { i -> here(); ensureActive(); r.render(src, d, i, nf) })
                            else com.subspace.stickerlab.anim.FrameStrip.of(listOf(r.render(src, d, frame, frames)))
                        }.getOrNull()
                    }
                    here()
                    kotlinx.coroutines.yield()
                    live = strip?.let { sel to it }
                    nodeLiveKey = key
                }
            }
            val stills = _nodeThumbs.value.stills.filterKeys { it in ids }.toMutableMap()
            ensureActive()
            _nodeThumbs.value = NodeThumbView(stills.toMap(), live, _nodeThumbs.value.ranges)

            val r = nodeStillRenderer?.takeIf { it.size == px } ?: FrameRenderer(px).also { nodeStillRenderer = it }
            val srcSmall = ImageCache({ previews }) { el -> ceil(px * el.transform.size * 1.3f).toInt() }
            var shown = System.nanoTime()
            val stillKeys = ids.associateWith { id -> listOf(nt.signature(m, id), base, px, frame, frames).hashCode() }
            val redraw = ids.filter { id -> nodeStillKeys[id] != stillKeys[id] || id !in stills }
            // the graph runs once for all of them
            val views = com.subspace.stickerlab.anim.NodeViews(modId, redraw)
            for (id in redraw) {
                here()
                kotlinx.coroutines.yield()
                val key = stillKeys.getValue(id)
                val d = nt.doc(doc, elId, modId, id) ?: continue
                val bmp = runCatching { com.subspace.stickerlab.anim.NodeViews.around(views) { r.render(srcSmall, d, frame, frames) } }.getOrNull() ?: continue
                stills[id] = bmp.asImageBitmap()
                nodeStillKeys[id] = key
                val now = System.nanoTime()
                if (now - shown > THUMB_PUBLISH_NS) { _nodeThumbs.value = NodeThumbView(stills.toMap(), live, _nodeThumbs.value.ranges); shown = now }
            }
            ensureActive()
            _nodeThumbs.value = NodeThumbView(stills.toMap(), live, _nodeThumbs.value.ranges)

            // and the range of each node's values
            val nr = com.subspace.stickerlab.anim.NodeRanges
            val rangeKey = stillKeys.keys.map { nt.signature(m, it) }.hashCode() * 31 + base
            if (rangeKey != nodeRangeKey) {
                val wants = ids.filter { id -> g.node(id)?.let { com.subspace.stickerlab.anim.NodeLib.of(it) }?.outs?.firstOrNull()?.type.let { it == com.subspace.stickerlab.anim.ST.FLOAT || it == com.subspace.stickerlab.anim.ST.VECTOR } }.map { com.subspace.stickerlab.anim.NodeRanges.Want(it) }
                val ranges = try { nr.sample(rangeSource(), doc, elId, modId, wants) { ensureActive() } } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyMap() }
                ensureActive()
                _nodeThumbs.value = _nodeThumbs.value.copy(ranges = ranges.entries.associate { it.key.node to nr.text(it.value) })
                nodeRangeKey = rangeKey
            }
        }
    }

    private var nodeRangeKey: Int? = null

    private val _outRanges = MutableStateFlow<Pair<String, Map<String, String>>?>(null)
    /** The node selected in the node editor and the range of each of its outputs, as text ([com.subspace.stickerlab.anim.NodeRanges.outputs]). */
    val outRanges: StateFlow<Pair<String, Map<String, String>>?> = _outRanges.asStateFlow()
    private var outRangeJob: Job? = null

    /** Samples the outputs of node [node] of Node effect [modId] on [elId] (null: none shown). What was found stays until the new is there. */
    fun requestOutRanges(elId: String, modId: String, node: String?) {
        val prev = outRangeJob
        prev?.cancel()
        if (node == null) { _outRanges.value = null; return }
        val doc = _ui.value.doc
        outRangeJob = viewModelScope.launch(Dispatchers.Default) {
            prev?.join()
            // a slider being dragged: wait for a short pause
            delay(120)
            here()
            val found = try { com.subspace.stickerlab.anim.NodeRanges.outputs(rangeSource(), doc, elId, modId, node) { ensureActive() } }
            catch (e: CancellationException) { throw e } catch (e: Exception) { emptyMap() }
            ensureActive()
            _outRanges.value = node to found
        }
    }

    private fun rangeSource() = com.subspace.stickerlab.anim.NodeRanges.SIZE.let { px -> ImageCache({ previews }) { el -> ceil(px * el.transform.size * 1.3f).toInt() } }

    /**
     * Keeps the Normalize nodes' sampled ranges right: a moment after a change the values that go
     * into them are sampled ([com.subspace.stickerlab.anim.NodeRanges.normalized]) and what was
     * found is stored in the effect, with the change itself (no undo step of its own).
     */
    private fun watchRanges() {
        val nr = com.subspace.stickerlab.anim.NodeRanges
        val nt = com.subspace.stickerlab.anim.NodeThumbs
        // what each effect was sampled for last
        val done = HashMap<String, Int>()
        viewModelScope.launch {
            _ui.map { it.doc.takeIf { _ -> it.loaded } }.distinctUntilChanged { a, b -> a === b }.collectLatest { doc ->
                if (doc == null) return@collectLatest
                val todo = doc.elements.flatMap { e -> e.mods.filter { nr.auto(it).isNotEmpty() }.map { e to it } }
                if (todo.isEmpty()) return@collectLatest
                delay(150)
                for ((e, m) in todo) {
                    if (e.isImage && !e.placeholder && previews[e.image] == null) continue
                    here()
                    val set = withContext(Dispatchers.Default) {
                        val key = nr.auto(m).map { nt.signature(m, it.id) }.hashCode() * 31 + nt.baseKey(doc, e.id, m.id) * 31 + imagesVersion
                        if (done[e.id + m.id] == key) null
                        else try { nr.normalized(rangeSource(), doc, e.id, m.id) { ensureActive() }.also { if (it.isEmpty()) done[e.id + m.id] = key } }
                        catch (x: CancellationException) { throw x } catch (x: Exception) { done[e.id + m.id] = key; null }
                    } ?: continue
                    if (set.isEmpty()) continue
                    val before = _ui.value.doc
                    // (changed meanwhile: it is sampled again)
                    if (before.element(e.id)?.mods?.firstOrNull { it.id == m.id } != m) continue
                    val committed = historyPos >= 0 && history[historyPos] == before
                    update { d -> d.updateElement(e.id) { x -> x.updateMod(m.id) { it.copy(params = it.params + set) } } }
                    if (committed) { history[historyPos] = _ui.value.doc; scheduleSave() }
                }
            }
        }
    }

    /** The stills follow the playhead once it is paused (scrubbing too), and the settings when they change. */
    private fun watchNodeThumbs() {
        if (nodeWatchJob != null) return
        nodeWatchJob = viewModelScope.launch {
            launch {
                kotlinx.coroutines.flow.combine(_index, _playing) { i, p -> if (p) null else i }
                    .collect { i -> if (i != null && i != nodeStillFrame) nodeThumbArgs?.let { (e, m, s) -> requestNodeThumbs(e, m, s) } }
            }
            launch {
                var last = appPrefs.settings.value.let { listOf(it.nodePreviews, it.nodePx, it.nodeSelPx, it.nodeAnimateSelected && !it.powerSave, it.previewDivisor) }
                appPrefs.settings.collect { st ->
                    val now = listOf(st.nodePreviews, st.nodePx, st.nodeSelPx, st.nodeAnimateSelected && !st.powerSave, st.previewDivisor)
                    if (now != last) { last = now; nodeThumbArgs?.let { (e, m, s) -> requestNodeThumbs(e, m, s) } }
                }
            }
        }
    }

    private fun clearNodeThumbs() {
        nodeThumbJob?.cancel()
        nodeStillKeys.clear(); nodeLiveKey = null; nodeRangeKey = null
        _nodeThumbs.value = NodeThumbView()
    }

    /** Node effect [modId] of [elId] previews no node any more (the node editor closed): it draws its Output again. */
    fun nodePreviewOff(elId: String, modId: String) {
        val m = _ui.value.doc.element(elId)?.mods?.firstOrNull { it.id == modId } ?: return
        val g = m.graph?.takeIf { it.view != null } ?: return
        edit { d -> d.updateElement(elId) { e -> e.updateMod(modId) { it.copy(graph = g.copy(view = null)) } } }
    }

    /** The node editor closed: its pictures and renderers are let go. */
    fun releaseNodeThumbs() {
        nodeWatchJob?.cancel(); nodeWatchJob = null
        nodeThumbArgs = null
        clearNodeThumbs()
        nodeStillRenderer = null; nodeLiveRenderer = null
        setSidePreview(null)
    }

    private var fxFramesRenderer: FrameRenderer? = null

    /** Draws the frames [at] of [doc] (the preview in an effect's header, [fxFramesDoc]) small, handing each to [done] (null: it could not be drawn). */
    internal suspend fun drawFxFrames(doc: AnimDoc, elId: String, at: List<Int>, done: (Int, ImageBitmap?) -> Unit) {
        // (a slider being dragged: once it rests)
        delay(120)
        if (_ui.value.exporting) return
        withContext(thumbThread) {
            // (every effect of the list has them)
            val px = if (at.size <= 16) 128 else 96
            val r = fxFramesRenderer?.takeIf { it.size == px } ?: FrameRenderer(px).also { fxFramesRenderer = it }
            val src = ImageCache({ previews }) { el -> ceil(px * el.transform.size * el.transform.maxScale.coerceIn(1f, 2.5f) * 1.3f).toInt() }
            val frames = doc.output.frames.coerceAtLeast(1)
            for (i in at) {
                here()
                ensureActive()
                val p = runCatching { r.render(src, doc, i, frames, elId == AnimDoc.CAMERA_ID).asImageBitmap() }.getOrNull()
                ensureActive()
                done(i, p)
            }
        }
    }

    // ---- blend menu previews (the effect in every blend mode) --------------------------------

    private val _blendPreviews = MutableStateFlow<Pair<BlendTarget, Map<Int, Painter>>?>(null)
    /** The blend menu's pictures: whose they are and one per blend mode (parts of one picture when drawn on the GPU). */
    val blendPreviews: StateFlow<Pair<BlendTarget, Map<Int, Painter>>?> = _blendPreviews.asStateFlow()
    private var blendJob: Job? = null
    private var blendKey: Any? = null
    private var blendRenderer: FrameRenderer? = null

    /** Draws [t] once in every one of its modes at [blendFrame] (Settings › Blend mode previews (px)). */
    fun requestBlendPreviews(t: BlendTarget) {
        val px = appPrefs.settings.value.blendPx
        // the scene as the preview shows it: "show alone", the camera's view or not
        val u = _ui.value
        val doc = previewDoc(u).takeIf { withBlend(it, t, 0) != null } ?: u.doc
        val cam = (u.cameraView && u.boneTool == null) || t.elId == AnimDoc.CAMERA_ID
        val frames = doc.output.frames.coerceAtLeast(1)
        val i = (_blendFrame.value ?: _index.value.also { _blendFrame.value = it }).coerceIn(0, frames - 1)
        // the document without the mode chosen: picking another one draws nothing again
        val key = listOf(t, px, withBlend(doc, t, 0) ?: return, i, imagesVersion, cam)
        if (key == blendKey && blendJob?.isActive == true) return
        if (key == blendKey && _blendPreviews.value?.let { it.first == t && it.second.size == t.count } == true) return
        blendKey = key
        val before = blendJob
        val kept = _blendPreviews.value?.takeIf { it.first == t }
        blendJob = viewModelScope.launch(Dispatchers.Default) {
            // one at a time: they share the renderer
            before?.cancelAndJoin()
            delay(120)
            val r = blendRenderer?.takeIf { it.size == px } ?: FrameRenderer(px).also { blendRenderer = it }
            val src = ImageCache({ previews }) { el -> ceil(px * el.transform.size * el.transform.maxScale.coerceIn(1f, 2.5f) * 1.3f).toInt() }
            val docs = List(t.count) { b -> withBlend(doc, t, b) ?: return@launch }
            r.newSheet()
            // the old pictures stay until each is drawn again
            val have = kept?.second?.toMutableMap() ?: mutableMapOf()
            // all in one picture; big ones in a few, to bound the GPU memory
            for (part in docs.indices.chunked((BLEND_SHEET_PIXELS / (px * px)).coerceAtLeast(4))) {
                here()
                ensureActive()
                val cols = ceil(kotlin.math.sqrt(part.size.toFloat())).toInt()
                val shared = com.subspace.stickerlab.anim.BlendSheet(t.elId, t.modId, sameResult = t is BlendTarget.Fx || t is BlendTarget.Scene)
                val sheet = r.renderSheet(src, part.map { docs[it] }, i, frames, cols, BLEND_SHEET_GAP, shared, cam) { isActive }?.asImageBitmap()
                if (sheet != null) {
                    val step = px + BLEND_SHEET_GAP
                    part.forEachIndexed { k, b -> have[b] = BitmapPainter(sheet, IntOffset(k % cols * step, k / cols * step), IntSize(px, px)) }
                    ensureActive()
                    _blendPreviews.value = t to have.toMap()
                } else for (b in part) {
                    // no GPU: one by one
                    here()
                    ensureActive()
                    val bmp = runCatching { r.render(src, docs[b], i, frames, cam) }.getOrNull()
                    // (not an old picture for good)
                    if (bmp == null) { have.remove(b); continue }
                    have[b] = BitmapPainter(bmp.asImageBitmap())
                    _blendPreviews.value = t to have.toMap()
                }
            }
        }
    }

    // ---- the layers as planes (Layers › Depth, the upper screen split) ---------------------------------

    private val _planePictures = MutableStateFlow<Map<String, android.graphics.Bitmap>>(emptyMap())
    /** Every drawn layer alone, as big as the frame ([PLANE_PX]), at the playhead (while playing: where it was last). */
    internal val planePictures: StateFlow<Map<String, android.graphics.Bitmap>> = _planePictures.asStateFlow()
    private var planeJob: Job? = null

    /** What the planes' pictures are drawn from: the scene without its depths and camera, so moving a layer in depth draws nothing again. */
    private data class PlaneScene(val doc: AnimDoc, val frame: Int, val images: Int)

    /** Keeps [planePictures] up to date while the planes view is open. */
    fun showPlanes(on: Boolean) {
        planeJob?.cancel()
        planeJob = null
        if (!on) { _planePictures.value = emptyMap(); return }
        planeJob = viewModelScope.launch(Dispatchers.Default) {
            var last: AnimDoc? = null
            var flat: AnimDoc? = null
            var frame = _index.value
            kotlinx.coroutines.flow.combine(_ui, _index, _playing, _frame) { u, i, p, _ ->
                if (!p) frame = i
                if (u.doc !== last) {
                    last = u.doc
                    flat = u.doc.copy(
                        elements = u.doc.elements.map { if (it.transform.depth == 0f) it else it.copy(transform = it.transform.copy(depth = 0f)) },
                        camera = u.doc.camera.let { c -> c.copy(mods = emptyList(), zeroAt = null, lens = emptyMap()) },
                    )
                }
                PlaneScene(flat!!, frame, imagesVersion)
            }.distinctUntilChanged().collectLatest { p ->
                // a slider being dragged: wait for a short pause
                delay(120)
                val doc = p.doc
                if (previews.isEmpty() && doc.elements.any { it.isImage }) return@collectLatest
                val r = FrameRenderer(PLANE_PX, allowGpu = false)
                val have = LinkedHashMap(_planePictures.value)
                val ids = doc.drawOrder().filter { it.kind.draws && doc.shown(it) }.map { it.id }
                have.keys.retainAll(ids.toSet())
                for (id in ids) {
                    here()
                    kotlinx.coroutines.yield()
                    have[id] = runCatching { r.render(previewCache, doc.copy(solo = setOf(id)), p.frame, doc.output.frames, cameraView = false) }.getOrNull() ?: continue
                    _planePictures.value = have.toMap()
                }
                _planePictures.value = have.toMap()
            }
        }
    }

    /** Dragging in the planes view: layer [id] (null: the camera's zero depth) [by] nearer (−) or further away (+). */
    fun moveInDepth(id: String?, by: Float) = update { movedInDepth(it, id, by) }

    // ---- the node side preview (a node's result beside the scene, the upper screen split) ------

    /** The node shown in the side preview: node [node] of Node effect [modId] on [elId]. */
    data class SidePreview(val elId: String, val modId: String, val node: String)

    private val _sidePreview = MutableStateFlow<SidePreview?>(null)
    /** What the side preview shows (the node's "Side preview" switch); null = off, the preview is whole. */
    val sidePreview: StateFlow<SidePreview?> = _sidePreview.asStateFlow()
    private val _sideFrame = MutableStateFlow<ImageBitmap?>(null)
    /** The split preview's picture: the whole frame at the playhead with the Node effect showing the node (as the preview draws it). */
    val sideFrame: StateFlow<ImageBitmap?> = _sideFrame.asStateFlow()
    private val PLANE_PX = 256
    private var sideJob: Job? = null
    private var sideRenderer: FrameRenderer? = null
    /** Frames drawn for the current document and node (a few, so a loop plays back without drawing again). */
    private val sideCache = java.util.LinkedHashMap<Int, ImageBitmap>(16, 0.75f, true)
    private var sideCacheKey: Any? = null
    private var sideCacheDoc: AnimDoc? = null

    /** Shows node [t]'s result beside the scene (null: the side preview closes). */
    fun setSidePreview(t: SidePreview?) {
        if (_sidePreview.value == t) return
        _sidePreview.value = t
        if (t == null) { sideJob?.cancel(); sideJob = null; _sideFrame.value = null; sideRenderer = null; synchronized(sideCache) { sideCache.clear() }; return }
        if (sideJob?.isActive == true) return
        sideJob = viewModelScope.launch {
            // the newest state only, a frame being drawn is finished first (playback is not held up by it)
            kotlinx.coroutines.flow.combine(_sidePreview, _ui, _index) { p, u, i -> Triple(p, u, i) }
                .conflate()
                .collect { (p, u, i) ->
                    if (p == null) return@collect
                    here()
                    val img = withContext(Dispatchers.Default) { sideFrameAt(p, u.doc, i, u.cameraView) }
                    if (img != null && _sidePreview.value == p) _sideFrame.value = img
                    else if (_sidePreview.value == p && u.doc.element(p.elId)?.mods?.firstOrNull { it.id == p.modId }?.graph?.node(p.node) == null) setSidePreview(null)
                }
        }
    }

    /** The whole frame [i] of [doc] with Node effect [p] showing its node (the Output: as it is). */
    private fun sideFrameAt(p: SidePreview, doc: AnimDoc, i: Int, cameraView: Boolean): ImageBitmap? {
        if (previews.isEmpty() && doc.elements.any { it.isImage }) return null
        val el = doc.element(p.elId) ?: return null
        val m = el.mods.firstOrNull { it.id == p.modId } ?: return null
        val g = m.graph ?: return null
        val n = g.node(p.node) ?: return null
        val view = if (n.type == com.subspace.stickerlab.anim.NodeLib.OUTPUT) null else n.id
        val d = doc.updateElement(p.elId) { e -> e.updateMod(p.modId) { it.copy(on = true, graph = g.copy(view = view)) } }
        val size = previewSize(doc)
        // the same document object (no edit since), node and look: the frames drawn still hold
        val key = listOf(System.identityHashCode(doc), p, size, cameraView, imagesVersion)
        synchronized(sideCache) {
            if (key != sideCacheKey || doc !== sideCacheDoc) { sideCache.clear(); sideCacheKey = key; sideCacheDoc = doc }
            sideCache[i]?.let { return it }
        }
        val r = sideRenderer?.takeIf { it.size == size } ?: FrameRenderer(size, allowGpu = false).also { sideRenderer = it }
        val img = runCatching { r.render(previewCache, d, i, d.output.frames, cameraView).asImageBitmap() }.getOrNull() ?: return null
        synchronized(sideCache) {
            if (key == sideCacheKey && doc === sideCacheDoc) {
                sideCache[i] = img
                while (sideCache.size > SIDE_CACHE) sideCache.remove(sideCache.keys.first())
            }
        }
        return img
    }

    /** Renders a short loop of every motion on the selected image (or the first one) for the Add motion menu. */
    fun requestMotionThumbs() {
        val u = _ui.value
        val sel = u.selected?.takeIf { it.isImage && !it.placeholder } ?: u.doc.elements.firstOrNull { it.isImage && !it.placeholder }
        val cachedOnly = cachedMotionsOnly
        val px = appPrefs.settings.value.livePreview
        val nf = THUMB_FRAMES / appPrefs.settings.value.previewDivisor
        val key = (if (cachedOnly) "cached" else "${sel?.image}/${sel?.id}") + "@$px/$nf"
        val names = com.subspace.stickerlab.data.MotionSettings.DEFAULT_ORDER
        if (key == motionThumbKey && motionLive.size == names.size) return
        val fresh = key != motionThumbKey
        if (fresh) motionLive.clear()
        motionThumbKey = key
        motionThumbJob?.cancel()
        motionThumbJob = viewModelScope.launch(Dispatchers.Default) {
            val sp = com.subspace.stickerlab.anim.StylePreviews
            // at once: the cached previews on the logo, replaced one by one below
            if (fresh) _motionThumbs.value = sp.cachedMotions(ctx, names)
            if (cachedOnly) {
                // the setting: the logo previews only (the missing ones drawn once and kept)
                val have = _motionThumbs.value.toMutableMap()
                for (n in names) {
                    if (n in have) { motionLive += n; continue }
                    here()
                    kotlinx.coroutines.yield()
                    have[n] = sp.fixedMotion(ctx, n) ?: continue
                    motionLive += n
                    _motionThumbs.value = have.toMap()
                }
                return@launch
            }
            // no image: the logo previews stay
            val base = sel?.let { sp.motionBase(it) } ?: return@launch
            val r = FrameRenderer(px)
            val have = _motionThumbs.value.toMutableMap()
            val src = ImageCache({ previews }) { el -> ceil(px * el.transform.size * 1.3f).toInt() }
            for (n in names) {
                if (n in motionLive) continue
                here()
                kotlinx.coroutines.yield()
                val doc = com.subspace.stickerlab.anim.DepthMotions.preview(n, sp.motionElement(base, n), base, AnimDoc(version = 2, output = u.doc.output))
                    ?: AnimDoc(version = 2, output = u.doc.output, elements = listOf(sp.motionElement(base, n)))
                val frames = runCatching { com.subspace.stickerlab.anim.FrameStrip.of(List(nf) { i -> r.render(src, doc, i, nf) }) }.getOrNull() ?: continue
                have[n] = frames
                motionLive += n
                _motionThumbs.value = have.toMap()
            }
        }
    }

    // ---- motion components ------------------------------------------------------------------

    /** Adds motion [name] to the selected element as its last component (card open). */
    fun addMotion(name: String) {
        val el = _ui.value.selected ?: return
        if (needsDepth(el, name)) {
            // (one undo step with the camera's field of view it needs)
            val off = _ui.value.doc.camera.let { !it.visible || it.lensValue("fov") <= 0f }
            edit { d -> com.subspace.stickerlab.anim.DepthMotions.shownBy(d, name).updateElement(el.id) { it.copy(motion = it.motion.added(name).withParts(name, newMotionParts.value)) } }
            setCameraView(true)
            if (off) tellDepthOn()
        } else editSel { it.copy(motion = it.motion.added(name).withParts(name, newMotionParts.value)) }
        com.subspace.stickerlab.ui.common.Folds.set("mo/${el.id}/$name", true)
    }

    fun removeMotion(name: String) = editSel { it.copy(motion = it.motion.removed(name)) }

    fun moveMotion(name: String, up: Boolean, live: Boolean = false) = editSel(live) { it.copy(motion = it.motion.moved(name, up)) }

    /** [name] all the way to the start ([up]) or the end of the motions. */
    fun moveMotionToEnd(name: String, up: Boolean) = editSel { it.copy(motion = it.motion.movedToEnd(name, up)) }

    /** Switches a component on / off without removing it (keeps its place in the order). */
    fun switchMotion(name: String, on: Boolean) = editSel { e ->
        val mo = e.motion
        e.copy(motion = mo.switched(name, on).copy(order = mo.components().let { c -> if (name in c) c else c + name }))
    }

    fun setMotionBlend(name: String, b: com.subspace.stickerlab.data.MotionBlend) = editSel { e ->
        e.copy(motion = e.motion.copy(blends = if (b == com.subspace.stickerlab.data.MotionBlend.ADD) e.motion.blends - name else e.motion.blends + (name to b)))
    }

    // ---- export ---------------------------------------------------------------------------

    /**
     * Renders the GIF, animated WebP or an MP4 of [loops] loops ([format]); [share] = hand it to
     * the share sheet, else save it to the gallery.
     */
    fun export(share: Boolean, format: ExportFormat = ExportFormat.GIF, loops: Int = 1) {
        val video = format.video
        if (images.isEmpty() && _ui.value.doc.elements.any { it.isImage }) return
        if (_ui.value.exporting) return
        val doc = _ui.value.doc
        val imgs = images
        val name = when (format) {
            ExportFormat.VIDEO -> com.subspace.stickerlab.anim.VideoExport.fileName(_ui.value.title)
            ExportFormat.WEBP -> GifExport.webpName(_ui.value.title)
            ExportFormat.GIF -> GifExport.fileName(_ui.value.title)
        }
        _ui.update { it.copy(exporting = true, exportStopping = false, progress = 0f, videoProgress = null) }
        com.subspace.stickerlab.anim.PreviewGifs.export(true)
        dropPreviewCaches()
        exportJob = viewModelScope.launch {
            val r = withContext(Dispatchers.Default) {
                runCatching {
                    val f = GifExport.shareFile(ctx, name)
                    val prog: (Float) -> Unit = { p -> _ui.update { it.copy(progress = p) } }
                    if (video) com.subspace.stickerlab.anim.VideoExport.write(imgs, doc, f, loops) { p ->
                        _ui.update { it.copy(progress = p.written / p.toWrite.toFloat(), videoProgress = p) }
                    } else if (format == ExportFormat.WEBP) GifExport.writeWebp(imgs, doc, f, prog)
                    else GifExport.write(imgs, doc, f, prog)
                    when {
                        share -> GifExport.shareUri(ctx, f) to f
                        video -> com.subspace.stickerlab.anim.VideoExport.saveToGallery(ctx, f, name) to f
                        else -> GifExport.saveToGallery(ctx, f, name, format.mime) to f
                    }
                }
            }
            r.onSuccess { (uri, f) ->
                val kb = f.length() / 1024
                _ui.update {
                    if (share) it.copy(exporting = false, shareUri = uri)
                    else it.copy(
                        exporting = false, exportedUri = uri,
                        exportDone = ExportDone(uri, format, if (video) "Movies/StickerLab" else "Pictures/StickerLab", kb),
                    )
                }
            }.onFailure { e ->
                val msg = if (e is CancellationException) "Cancelled" else "Saving failed: ${e.message}"
                _ui.update { it.copy(exporting = false, message = msg) }
            }
        }
        // done, failed or cancelled: the preview keeps layers again
        exportJob?.invokeOnCompletion {
            com.subspace.stickerlab.anim.LayerCache.paused = false
            com.subspace.stickerlab.anim.PreviewGifs.export(false)
            _ui.update { it.copy(exporting = false, exportStopping = false) }
        }
    }

    /**
     * Lets go of everything kept for the editor's preview (rendered frames, earlier documents'
     * frames, prepared images, GPU layers) so an export has the memory. Main thread. The preview
     * builds them again when it is next drawn; filling ahead waits until the export is done.
     */
    private fun dropPreviewCaches() {
        ahead?.cancel()
        frameCache = null
        recentCaches.clear()
        publishCachedFrames()
        previewCache.clear()
        // the ahead workers' renderers and their buffers: made again when the preview needs them
        synchronized(this) { aheadRendererList = emptyList() }
        com.subspace.stickerlab.anim.ScratchPool.clear()
        com.subspace.stickerlab.anim.LayerCache.paused = true
    }

    /** Renders the frame on screen at the output size and saves it as a PNG in Pictures/StickerLab/Frames. */
    fun snapshotFrame() {
        if (images.isEmpty() && _ui.value.doc.elements.any { it.isImage }) return
        if (_ui.value.exporting || snapJob?.isActive == true) return
        val doc = _ui.value.doc
        val imgs = images
        val i = _index.value.coerceIn(0, doc.output.frames - 1)
        val name = GifExport.frameName(_ui.value.title, i)
        _ui.update { it.copy(snapping = true) }
        snapJob = viewModelScope.launch {
            val r = withContext(Dispatchers.Default) {
                runCatching {
                    val f = GifExport.shareFile(ctx, name)
                    GifExport.writeFramePng(imgs, doc, i, f)
                    GifExport.saveToGallery(ctx, f, name, "image/png", GifExport.FRAMES_FOLDER)
                }
            }
            _ui.update { u ->
                r.fold(
                    { uri -> u.copy(snapping = false, exportedUri = uri, message = "Frame ${i + 1} saved to Pictures/${GifExport.FRAMES_FOLDER}") },
                    { e -> u.copy(snapping = false, message = if (e is CancellationException) "Cancelled" else "Saving the frame failed: ${e.message}") },
                )
            }
        }
    }

    /** The frame being drawn is finished first: until then it still counts as exporting ([export]'s end lets the preview go on). */
    fun cancelExport() {
        val job = exportJob?.takeIf { it.isActive } ?: return
        _ui.update { it.copy(exportStopping = true) }
        job.cancel()
    }

    fun clearShare() = _ui.update { it.copy(shareUri = null) }
    fun clearExportDone() = _ui.update { it.copy(exportDone = null) }

    /** Preview through the camera on / off (exports always look through it). */
    fun setCameraView(on: Boolean) {
        lookThroughCamera(on)
        cameraKept = on
        dir?.let { d -> runCatching { LabStore.saveCameraView(d, on) } }
    }

    /** The camera view as the user left it: kept with the project. */
    @Volatile private var cameraKept = false

    /** The camera view for a while only (the Depth view, a motion being tried); [keptCameraView] goes back. */
    fun lookThroughCamera(on: Boolean) = _ui.update { it.copy(cameraView = on, placing = if (on) null else it.placing) }
    fun keptCameraView() { if (_ui.value.cameraView != cameraKept) lookThroughCamera(cameraKept) }

    fun clearMessage() = _ui.update { it.copy(message = null) }
    fun showMessage(m: String) = _ui.update { it.copy(message = m) }

    /** Color of the selected image's picture at normalized ([nx], [ny]). */
    fun sampleColor(nx: Float, ny: Float): Int? {
        val el = _ui.value.selected ?: return null
        return previews[el.image]?.let { ImagePrep.sample(it, nx, ny) }
    }

    override fun onCleared() {
        ctx.unregisterComponentCallbacks(com.subspace.stickerlab.anim.LayerCache.callbacks)
        com.subspace.stickerlab.anim.LayerCache.clear()
        com.subspace.stickerlab.anim.LayerHistory.clear()
        saveJob?.cancel()
        if (historyPos >= 0) {
            // last changes: written even though the screen is gone
            kotlinx.coroutines.runBlocking(NonCancellable + Dispatchers.IO) {
                saveNow(closing = true)
                dir?.let { d -> EditHistory.save(d, history, historyPos) }
            }
        }
        com.subspace.stickerlab.anim.PreviewGifs.pause(false)
    }

    companion object {
        /** Preview frame edge (px). */
        const val PREVIEW = 400
        const val EDITOR_MIN_SIZE = 128
        const val EDITOR_MAX_SIZE = 2048
        const val THUMB = 128
        private const val SAVE_WITHIN_MS = 3_000L
        /** Edge of the hierarchy rows' previews. */
        const val LAYER_PREVIEW = 96
        const val THUMB_FRAMES = 12
        /** Frames the split preview keeps drawn. */
        const val SIDE_CACHE = 24
        /** The blend menu's pictures drawn together: pixels of them at once (all of them at the usual sizes), and the gap between two. */
        private const val BLEND_SHEET_PIXELS = 40 * 96 * 96
        private const val BLEND_SHEET_GAP = 2
        /** The add menus show newly drawn previews at most this often (ns). */
        private const val THUMB_PUBLISH_NS = 150_000_000L
        /** Shaders made ready: this long after an effect is tried, after the add menu's tiles came to rest, after a project was opened. */
        private const val WARM_TRIED_MS = 300L
        private const val WARM_REST_MS = 700L
        private const val WARM_PROJECT_MS = 4000L
        private const val WARM_GAP_MS = 60L
        /** At most so many at a time (about what an add menu shows). */
        private const val WARM_TILES = 40
        /** Background variation previews: size (pixels) and frames per loop. */
        const val MAX_HISTORY = 100
        /** Most background workers rendering preview frames ahead of playback. */
        const val AHEAD_WORKERS = 5
        /** Thread priority (nice) of the ahead workers while they draw ([behindLive]). */
        const val AHEAD_PRIORITY = 4
        /** How long the document must stay unchanged before frames are rendered ahead (ms). */
        const val AHEAD_SETTLE_MS = 120L
        /** Frames drawn ahead of the playhead while an effect or motion is only tried. */
        const val TRY_AHEAD = 10
        /** Size of the Bone Editor's animated split view (smaller than the preview: many frames are kept). */
        const val TEST_SIZE = 256
        /** The split view keeps its frames up to this many (longer loops are drawn as they play). */
        const val MAX_TEST_FRAMES = 120
        /** Side of the painted weights picture (Weight mode). */
        const val WEIGHT_IMG = 256
        /** A weight stroke is shown at most every this many ms while dragging. */
        const val WEIGHT_SHOW_MS = 125L
        /** A frame drawn for longer than this shows the spinner (ms). */
        const val SPINNER_DELAY_MS = 150L
        /** Share of the cache memory setting for finished preview frames (the rest: element layers). */
        const val FRAME_SHARE = 4
        /** The most preview frames kept at once, the recent versions' included (see frameCacheFor). */
        const val MAX_FRAMES = 1000
        /** Frame caches of earlier documents kept (undo / redo / a value set back show at once). */
        const val RECENT_CACHES = 4
        val ANCHOR_COLORS = listOf(0xFFFF4081.toInt(), 0xFF00E676.toInt(), 0xFFFFC400.toInt(), 0xFF2979FF.toInt(), 0xFFD500F9.toInt(), 0xFFFF6D00.toInt())
    }
}
