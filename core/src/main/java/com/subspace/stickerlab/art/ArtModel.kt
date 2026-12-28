package com.subspace.stickerlab.art

import com.subspace.stickerlab.data.VisualMod
import kotlinx.serialization.Serializable
import java.util.UUID

/*
 * The data of a drawing made in the Texture Editor. It is kept inside its scene element
 * ([com.subspace.stickerlab.data.Element.art]) and knows nothing of the scene; of the rest of the
 * app it only uses the effects ([ArtNode.fx]), as plain values.
 *
 * Units: one art unit = one pixel of a pixel layer. x runs right, y down, angles in degrees
 * clockwise. The canvas is the rectangle [ArtDoc.x] / [ArtDoc.y] / [ArtDoc.w] / [ArtDoc.h]; cropping
 * it moves the rectangle, never the parts.
 */

object ArtIds {
    fun new(): String = "a" + UUID.randomUUID().toString().replace("-", "").take(8)
}

@Serializable
data class ArtDoc(
    val x: Float = 0f,
    val y: Float = 0f,
    val w: Int = SIZE,
    val h: Int = SIZE,
    /** The top level parts, drawn in this order (first = at the back). */
    val nodes: List<ArtNode> = emptyList(),
    val parallax: ArtParallax = ArtParallax(),
) {
    val long: Int get() = maxOf(w, h).coerceAtLeast(1)

    companion object {
        const val SIZE = 1024
        const val MIN_SIZE = 16
        /** The largest canvas edge: a pixel layer of it takes 16 MB. */
        const val MAX_SIZE = 2048
    }
}

enum class ArtKind(val label: String) {
    /** Holds other parts; with [ArtNode.combine] their outlines become one shape in the group's own look. */
    GROUP("Group"),
    /** A parametric primitive ([ArtShape]). */
    SHAPE("Shape"),
    /** A free vector outline ([ArtPath]). */
    PATH("Path"),
    /** A pixel layer ([ArtPixels]). */
    PIXELS("Pixels"),
}

/** How a part is combined with what is drawn below it. */
enum class ArtBlend(val label: String) {
    NORMAL("Normal"), MULTIPLY("Multiply"), SCREEN("Screen"), OVERLAY("Overlay"), ADD("Add"),
    SOFT_LIGHT("Soft light"), HARD_LIGHT("Hard light"), DARKEN("Darken"), LIGHTEN("Lighten"),
    COLOR_DODGE("Color dodge"), COLOR_BURN("Color burn"), DIFFERENCE("Difference"), EXCLUSION("Exclusion"),
    HUE("Hue"), SATURATION("Saturation"), COLOR("Color"), LUMINOSITY("Luminosity"),
}

/** Inside a combined group ([ArtNode.combine]): what a part's outline does to the outlines below it. */
enum class ArtOp(val label: String) { ADD("Add"), SUBTRACT("Cut out"), INTERSECT("Overlap"), EXCLUDE("Exclude") }

/** Part space → its parent's: scaled, turned (both about the part's own 0 / 0), then moved to [x] / [y]. */
@Serializable
data class ArtPlace(
    val x: Float = 0f,
    val y: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotation: Float = 0f,
) {
    val isIdentity get() = x == 0f && y == 0f && scaleX == 1f && scaleY == 1f && rotation == 0f
}

/** One part of a drawing: a group, a vector shape or a pixel layer. */
@Serializable
data class ArtNode(
    val id: String = ArtIds.new(),
    val name: String = "",
    val kind: ArtKind = ArtKind.GROUP,
    val visible: Boolean = true,
    /** Cannot be picked, moved or drawn on. */
    val locked: Boolean = false,
    /** PIXELS: painting keeps the layer's transparency. */
    val alphaLock: Boolean = false,
    val opacity: Float = 1f,
    val blend: ArtBlend = ArtBlend.NORMAL,
    /** Only shown where the next part below that does not clip has something ("clip to layer below"). */
    val clip: Boolean = false,
    val place: ArtPlace = ArtPlace(),
    /** Parallax: + = further away, − = nearer (−1..1), on top of its group's. */
    val depth: Float = 0f,
    /** GROUP: its parts, first = at the back. */
    val children: List<ArtNode> = emptyList(),
    /** GROUP: folded in the hierarchy. */
    val folded: Boolean = false,
    /** GROUP: its vector parts are one outline ([op] of each part), drawn with this group's [style]. */
    val combine: Boolean = false,
    /** Inside a combined group: what this part's outline does. */
    val op: ArtOp = ArtOp.ADD,
    val shape: ArtShape? = null,
    val path: ArtPath? = null,
    /** SHAPE, PATH and combined groups. */
    val style: ArtStyle = ArtStyle(),
    val pixels: ArtPixels? = null,
    val mask: ArtMask? = null,
    /** Effects on this part (with everything in it), in this order. */
    val fx: List<VisualMod> = emptyList(),
    /** Switches all of [fx]. */
    val fxOn: Boolean = true,
) {
    val isGroup get() = kind == ArtKind.GROUP
    /** Has an outline of its own (a primitive or a path). */
    val isVector get() = kind == ArtKind.SHAPE || kind == ArtKind.PATH
    /** Has a [style]. */
    val styled get() = isVector || (isGroup && combine)
    val activeFx: List<VisualMod> get() = if (!fxOn || fx.isEmpty()) emptyList() else fx.filter { it.on && it.opacity > 0f }
    val title: String get() = name.ifBlank { if (kind == ArtKind.SHAPE) shape?.kind?.label ?: kind.label else kind.label }
}

/** The primitives. Their settings and outlines: [ArtShapes]. */
enum class ArtShapeKind(val label: String) {
    RECT("Rectangle"), ELLIPSE("Ellipse"), TRIANGLE("Triangle"), POLYGON("Polygon"), STAR("Star"), HEART("Heart"),
    RING("Ring"), PIE("Pie"), DIAMOND("Diamond"), PARALLELOGRAM("Parallelogram"), TRAPEZOID("Trapezoid"),
    ARROW("Arrow"), CROSS("Cross"), BURST("Burst"), GEAR("Gear"), FLOWER("Flower"), CLOUD("Cloud"), DROP("Drop"),
    MOON("Moon"), BUBBLE("Speech bubble"), LINE("Line"), WAVE("Wave"), SPIRAL("Spiral"),
}

/**
 * A primitive: [w] × [h] around its part's 0 / 0, with its own settings by key ([params], missing =
 * default, see [ArtShapes.params]). Stays editable until it is turned into a path or pixels.
 */
@Serializable
data class ArtShape(
    val kind: ArtShapeKind = ArtShapeKind.RECT,
    val w: Float = 400f,
    val h: Float = 400f,
    val params: Map<String, Float> = emptyMap(),
)

/** A vector outline of one or more lines ([subs]) in part space. [evenOdd]: overlaps are holes. */
@Serializable
data class ArtPath(val subs: List<ArtSub> = emptyList(), val evenOdd: Boolean = false) {
    val isEmpty get() = subs.none { it.points.size > 1 }
}

@Serializable
data class ArtSub(val points: List<ArtPoint> = emptyList(), val closed: Boolean = true)

/**
 * A point of an outline with its two Bézier handles, relative to it: [ix] / [iy] toward the point
 * before, [ox] / [oy] toward the next one (both 0 = a straight line on that side). [smooth]: the
 * handles stay in one line while edited.
 */
@Serializable
data class ArtPoint(
    val x: Float, val y: Float,
    val ix: Float = 0f, val iy: Float = 0f,
    val ox: Float = 0f, val oy: Float = 0f,
    val smooth: Boolean = false,
) {
    val hasIn get() = ix != 0f || iy != 0f
    val hasOut get() = ox != 0f || oy != 0f
}

enum class ArtPaintKind(val label: String) { NONE("None"), SOLID("Color"), LINEAR("Linear"), RADIAL("Radial"), SWEEP("Sweep") }

/** What fills an outline or its line: one color, or a gradient from [color] to [color2] across the shape's box. */
@Serializable
data class ArtPaint(
    val kind: ArtPaintKind = ArtPaintKind.SOLID,
    val color: Int = 0xFFFFD43B.toInt(),
    val color2: Int = 0xFFFF6B6B.toInt(),
    val angle: Float = 90f,
)

enum class ArtCap(val label: String) { ROUND("Round"), BUTT("Flat"), SQUARE("Square") }
enum class ArtJoin(val label: String) { ROUND("Round"), MITER("Sharp"), BEVEL("Cut") }

@Serializable
data class ArtStyle(
    val fill: ArtPaint = ArtPaint(),
    val line: ArtPaint = ArtPaint(kind = ArtPaintKind.NONE, color = 0xFF1B1B1F.toInt()),
    /** Line width in art units. */
    val width: Float = 16f,
    val cap: ArtCap = ArtCap.ROUND,
    val join: ArtJoin = ArtJoin.ROUND,
    /** Dash and gap length in line widths; [dash] 0 = a solid line. */
    val dash: Float = 0f,
    val gap: Float = 2f,
    /** The line is drawn under the fill (only its outer half shows). */
    val lineBehind: Boolean = false,
)

/**
 * A pixel layer's picture: [w] × [h] pixels, its top left at [x] / [y] in part space. [png] = the
 * picture as Base64 PNG (empty = fully transparent). [rev] names this very content: anything that
 * changes a pixel gives it a new one, so whatever was drawn from the old one is never reused.
 */
@Serializable
data class ArtPixels(
    val x: Float = 0f,
    val y: Float = 0f,
    val w: Int = ArtDoc.SIZE,
    val h: Int = ArtDoc.SIZE,
    val rev: String = ArtIds.new(),
    val png: String = "",
)

/**
 * A layer mask: the part shows where the alpha of [pixels] is ([invert]: where it is not). It sits
 * in the parent's space as it was while the part was at [at], and moves with the part from there.
 */
@Serializable
data class ArtMask(
    val pixels: ArtPixels = ArtPixels(),
    val at: ArtPlace = ArtPlace(),
    val on: Boolean = true,
    val invert: Boolean = false,
)

enum class ArtSway(val label: String) { NONE("Still"), SIDE("Side to side"), UPDOWN("Up and down"), CIRCLE("Circle"), EIGHT("Figure 8") }

/**
 * How parts at different depths ([ArtNode.depth]) move against each other: the view point is [viewX]
 * / [viewY] (−1..1), swayed around it by [sway] ([cycles] whole times per loop, so it stays seamless),
 * plus [camera] times the way the scene's camera moved.
 */
@Serializable
data class ArtParallax(
    val on: Boolean = true,
    /** How far a part at depth 1 moves at view 1, as a share of the canvas. */
    val amount: Float = 0.12f,
    val viewX: Float = 0f,
    val viewY: Float = 0f,
    val sway: ArtSway = ArtSway.NONE,
    val swaySize: Float = 0.5f,
    val cycles: Int = 1,
    /** Far parts are drawn smaller, near ones larger (share at depth 1). */
    val zoom: Float = 0f,
    val camera: Float = 1f,
)

/** Working copies of pixel layers: [ArtPixels.rev] → what is in them now. */
fun interface ArtPixelSource {
    /** The picture of [p] (null = empty). The bitmap may be larger or newer than [p]'s own text says. */
    fun bitmap(p: ArtPixels): android.graphics.Bitmap?
}
