package com.subspace.stickerlab.ui.art

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.HighlightAlt
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Polyline
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.ui.graphics.vector.ImageVector
import com.subspace.stickerlab.art.ArtBrush
import com.subspace.stickerlab.art.ArtBrushMode
import com.subspace.stickerlab.art.ArtBrushes
import com.subspace.stickerlab.art.ArtDoc
import com.subspace.stickerlab.art.ArtSelectOp
import com.subspace.stickerlab.art.ArtSelection
import com.subspace.stickerlab.art.ArtShapeKind
import com.subspace.stickerlab.art.ArtStyle

/** The tools of the rail. [paints] = works on pixels. */
enum class ArtTool(val label: String, val icon: ImageVector, val paints: Boolean = false) {
    MOVE("Move", Icons.Filled.OpenWith),
    POINTS("Points", Icons.Filled.Polyline),
    SHAPE("Shape", Icons.Filled.Category),
    PEN("Pen", Icons.Filled.Timeline),
    LINE("Line", Icons.Filled.Gesture),
    BRUSH("Brush", Icons.Filled.Brush, true),
    ERASER("Eraser", Icons.Filled.AutoFixNormal, true),
    BLEND("Blend", Icons.Filled.BlurOn, true),
    FILL("Fill", Icons.Filled.FormatColorFill, true),
    GRADIENT("Gradient", Icons.Filled.Gradient, true),
    SELECT("Select", Icons.Filled.HighlightAlt, true),
    PICK("Pick", Icons.Filled.Colorize, true),
    ;

    /** Draws with one of [ArtUi.brushes]. */
    val brushes get() = this == BRUSH || this == ERASER || this == BLEND
}

/** The rail's groups: placing, vector (and the color picker), pixels. */
internal val TOOL_GROUPS = listOf(
    listOf(ArtTool.MOVE, ArtTool.POINTS),
    listOf(ArtTool.SHAPE, ArtTool.PEN, ArtTool.LINE, ArtTool.PICK),
    listOf(ArtTool.BRUSH, ArtTool.ERASER, ArtTool.BLEND, ArtTool.FILL, ArtTool.GRADIENT, ArtTool.SELECT),
)

enum class ArtSelectKind(val label: String) { RECT("Box"), ELLIPSE("Oval"), LASSO("Lasso"), WAND("Wand") }

/** What the bucket and the wand look at to find the borders of an area. */
enum class ArtLookAt(val label: String) { ALL("Picture"), LAYER("Layer") }

/** Everything the Texture Editor's screen shows, apart from the picture. */
data class ArtUi(
    val doc: ArtDoc = ArtDoc(),
    val selected: String? = null,
    val tool: ArtTool = ArtTool.MOVE,
    /** Painting goes onto the selected part's mask. */
    val onMask: Boolean = false,
    val color: Int = 0xFF1B1B1F.toInt(),
    /** The gradient's other end; a tap on it swaps the two. */
    val color2: Int = 0xFFFFFFFF.toInt(),
    /** The brush of each brush tool. */
    val brushes: Map<ArtTool, ArtBrush> = mapOf(
        ArtTool.BRUSH to ArtBrushes.byMode(ArtBrushMode.PAINT).first(),
        ArtTool.ERASER to ArtBrushes.byMode(ArtBrushMode.ERASE).first(),
        ArtTool.BLEND to ArtBrushes.byMode(ArtBrushMode.SMUDGE).first(),
    ),
    /** The look of the next vector part. */
    val style: ArtStyle = ArtStyle(),
    val shapeKind: ArtShapeKind = ArtShapeKind.RECT,
    /** Selected pixels, in canvas pixels (0 / 0 = the canvas' top left); null = everything. */
    val area: ArtSelection? = null,
    val areaKind: ArtSelectKind = ArtSelectKind.LASSO,
    val areaOp: ArtSelectOp = ArtSelectOp.REPLACE,
    val tolerance: Float = 0.15f,
    val gapClose: Int = 0,
    val lookAt: ArtLookAt = ArtLookAt.ALL,
    val radial: Boolean = false,
    /** POINTS: the picked point (line, index). */
    val point: Pair<Int, Int>? = null,
    /** PEN: the path being drawn. */
    val pen: String? = null,
    /** The finger's trail (canvas x, y pairs) of a lasso, a freehand line, a box or a gradient. */
    val trail: List<Float> = emptyList(),
    /** Lines the moved part snapped to: canvas x, canvas y (null = none). */
    val snapX: Float? = null,
    val snapY: Float? = null,
    /** Output pixels per art unit. */
    val detail: Float = 1f,
    val playing: Boolean = false,
    /** Loop time shown (0..1). */
    val time: Float = 0f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val message: String? = null,
) {
    /** The brush of the tool in hand. */
    val brush: ArtBrush? get() = brushes[tool]
}
