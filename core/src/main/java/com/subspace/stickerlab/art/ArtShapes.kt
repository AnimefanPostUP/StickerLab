package com.subspace.stickerlab.art

import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The parametric primitives: the settings of each ([params]) and what they look like ([outline]).
 * Sizes among the settings are shares of the shape's own box, so a primitive keeps its look at any size.
 */
object ArtShapes {
    private fun f(key: String, label: String, min: Float, max: Float, def: Float, track: TrackHint = TrackHint.PLAIN, format: String? = null, visible: ((key: (String) -> Float) -> Boolean)? = null) =
        ParamSpec(key, label, min, max, def, ParamKind.FLOAT, track = track, format = format, visible = visible)

    private fun n(key: String, label: String, min: Int, max: Int, def: Int) =
        ParamSpec(key, label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, format = "%.0f")

    private fun on(key: String, label: String, def: Boolean, visible: ((key: (String) -> Float) -> Boolean)? = null) =
        ParamSpec(key, label, 0f, 1f, if (def) 1f else 0f, ParamKind.BOOL, visible = visible)

    private fun pick(key: String, label: String, options: List<String>, visible: ((key: (String) -> Float) -> Boolean)? = null) =
        ParamSpec(key, label, 0f, (options.size - 1).toFloat(), 0f, ParamKind.CHOICE, options, visible = visible)

    private val each: (key: (String) -> Float) -> Boolean = { it("each") > 0.5f }

    /** One corner of a rectangle: not set (−1) = like the others. */
    private fun oneCorner(key: String, label: String) = f(key, label, 0f, 1f, -1f, TrackHint.SOFTNESS, visible = each)

    private fun corner(def: Float = 0f) = f("corner", "Rounded corners", 0f, 1f, def, TrackHint.SOFTNESS)
    private val soft = on("soft", "Softer curve", false) { it("corner") > 0f }
    private fun angle(key: String, label: String, min: Float, max: Float, def: Float) = f(key, label, min, max, def, TrackHint.ANGLE, "%.0f°")

    private val specs: Map<ArtShapeKind, List<ParamSpec>> = ArtShapeKind.entries.associateWith { build(it) }

    private fun build(kind: ArtShapeKind): List<ParamSpec> = when (kind) {
        ArtShapeKind.RECT -> listOf(
            corner(0.15f),
            pick("style", "Corner style", listOf("Round", "Cut", "Inward")),
            on("each", "Corners one by one", false),
            oneCorner("cornerTL", "Top left"), oneCorner("cornerTR", "Top right"),
            oneCorner("cornerBR", "Bottom right"), oneCorner("cornerBL", "Bottom left"),
        )
        ArtShapeKind.ELLIPSE -> emptyList()
        ArtShapeKind.TRIANGLE -> listOf(corner(), soft, f("tip", "Tip position", -1f, 1f, 0f, format = "%+.2f"))
        ArtShapeKind.POLYGON -> listOf(n("points", "Points", 3, 24, 6), corner(), soft, f("curve", "Bulging sides", -1f, 1f, 0f, format = "%+.2f"))
        ArtShapeKind.STAR -> listOf(
            n("points", "Points", 3, 32, 5), f("inner", "Inner size", 0.05f, 0.95f, 0.45f, TrackHint.WIDTH),
            corner(), f("innerCorner", "Rounded inner corners", 0f, 1f, 0f, TrackHint.SOFTNESS),
            on("soft", "Softer curve", false) { it("corner") > 0f || it("innerCorner") > 0f },
            f("twist", "Twist", -1f, 1f, 0f, format = "%+.2f"),
        )
        ArtShapeKind.HEART -> listOf(f("notch", "Notch depth", 0f, 1f, 0.5f, TrackHint.HEIGHT), f("point", "Pointiness", 0f, 1f, 0.5f, TrackHint.SOFTNESS))
        ArtShapeKind.RING -> listOf(f("thickness", "Thickness", 0.02f, 0.98f, 0.3f, TrackHint.WIDTH), angle("start", "Start", -180f, 180f, 0f), angle("sweep", "Length", 5f, 360f, 360f))
        ArtShapeKind.PIE -> listOf(angle("start", "Start", -180f, 180f, 0f), angle("sweep", "Size", 5f, 360f, 270f), f("inner", "Hole", 0f, 0.95f, 0f, TrackHint.WIDTH))
        ArtShapeKind.DIAMOND -> listOf(corner(), soft)
        ArtShapeKind.PARALLELOGRAM -> listOf(f("slant", "Slant", -0.9f, 0.9f, 0.25f, format = "%+.2f"), corner(), soft)
        ArtShapeKind.TRAPEZOID -> listOf(f("top", "Top width", 0f, 1f, 0.6f, TrackHint.WIDTH), corner(), soft)
        ArtShapeKind.ARROW -> listOf(
            f("head", "Head length", 0.1f, 1f, 0.45f, TrackHint.WIDTH), f("headWidth", "Head width", 0.2f, 1f, 1f, TrackHint.HEIGHT),
            f("shaft", "Shaft", 0.05f, 1f, 0.45f, TrackHint.HEIGHT), corner(), soft, on("double", "Two heads", false),
        )
        ArtShapeKind.CROSS -> listOf(f("arm", "Arm width", 0.05f, 0.95f, 0.33f, TrackHint.WIDTH), corner(), soft)
        ArtShapeKind.BURST -> listOf(n("points", "Points", 5, 60, 16), f("inner", "Inner size", 0.3f, 0.98f, 0.78f, TrackHint.WIDTH), on("round", "Rounded", false))
        ArtShapeKind.GEAR -> listOf(
            n("teeth", "Teeth", 4, 40, 10), f("depth", "Tooth depth", 0.03f, 0.6f, 0.2f, TrackHint.HEIGHT),
            f("width", "Tooth width", 0.1f, 0.9f, 0.5f, TrackHint.WIDTH), f("hole", "Hole", 0f, 0.95f, 0.4f, TrackHint.WIDTH),
        )
        ArtShapeKind.FLOWER -> listOf(n("petals", "Petals", 3, 24, 6), f("depth", "Petal depth", 0.02f, 0.9f, 0.4f, TrackHint.HEIGHT), f("hole", "Hole", 0f, 0.95f, 0f, TrackHint.WIDTH))
        ArtShapeKind.CLOUD -> listOf(n("bumps", "Bumps", 3, 14, 5), f("puff", "Puffiness", 0f, 1f, 0.6f, TrackHint.SOFTNESS))
        ArtShapeKind.DROP -> listOf(f("point", "Pointiness", 0f, 1f, 0.6f, TrackHint.SOFTNESS))
        ArtShapeKind.MOON -> listOf(f("phase", "Thickness", 0.05f, 0.95f, 0.35f, TrackHint.WIDTH))
        ArtShapeKind.BUBBLE -> listOf(
            pick("style", "Form", listOf("Box", "Round", "Thought")),
            f("corner", "Rounded corners", 0f, 1f, 0.5f, TrackHint.SOFTNESS) { Math.round(it("style")) == 0 },
            f("tailPos", "Tail position", -1f, 1f, -0.25f, format = "%+.2f"), f("tail", "Tail length", 0f, 0.6f, 0.28f, TrackHint.HEIGHT),
            f("tailWidth", "Tail width", 0.03f, 0.6f, 0.2f, TrackHint.WIDTH), f("lean", "Tail lean", -1f, 1f, -0.35f, format = "%+.2f"),
        )
        ArtShapeKind.LINE -> listOf(
            f("thickness", "Thickness", 0.02f, 1f, 0.25f, TrackHint.WIDTH), f("ends", "Round ends", 0f, 1f, 1f, TrackHint.SOFTNESS),
            pick("heads", "Arrow heads", listOf("None", "End", "Start", "Both")),
            f("head", "Head length", 0.2f, 2f, 1f, TrackHint.WIDTH) { it("heads") > 0.5f },
        )
        ArtShapeKind.WAVE -> listOf(
            n("waves", "Waves", 1, 20, 3), f("height", "Wave height", 0f, 1f, 1f, TrackHint.HEIGHT),
            f("thickness", "Thickness", 0.02f, 0.9f, 0.18f, TrackHint.WIDTH), on("ends", "Round ends", true),
        )
        ArtShapeKind.SPIRAL -> listOf(
            f("turns", "Turns", 0.5f, 10f, 3f, format = "%.1f"), f("thickness", "Thickness", 0.05f, 0.95f, 0.45f, TrackHint.WIDTH),
            f("inner", "Empty center", 0f, 0.8f, 0f, TrackHint.WIDTH), on("ends", "Round ends", true),
        )
    }

    /** The settings of [kind], in the order they are shown. */
    fun params(kind: ArtShapeKind): List<ParamSpec> = specs.getValue(kind)

    /** Setting [key] of [s]: its value, or the default. A corner of a rectangle that is not set has the common one. */
    fun value(s: ArtShape, key: String): Float {
        val p = params(s.kind).firstOrNull { it.key == key } ?: return s.params[key]?.takeIf { it.isFinite() } ?: 0f
        val v = s.params[key]?.takeIf { it.isFinite() } ?: p.default
        if (p.default < p.min && v < p.min) return value(s, "corner")
        return p.clamp(v)
    }

    /** The outline of [s] around 0 / 0. */
    fun outline(s: ArtShape): ArtPath {
        fun edge(v: Float) = if (v.isFinite()) kotlin.math.abs(v).coerceAtLeast(0.01f) else 0.01f
        return ArtShapeOutlines(s, edge(s.w), edge(s.h)).build()
    }

    /**
     * The same picture as an old Shape element with the values [shape] (keys of ShapeSpecs): its long
     * edge of 200 units becomes 1000. Old pictures were cut to the outline, so the primitive has the
     * outline's own box. Turning ("rotate"), fill and line are the caller's.
     */
    fun fromLegacy(shape: Map<String, Float>): ArtShape {
        fun v(key: String, def: Float) = shape[key]?.takeIf { it.isFinite() } ?: def
        val aspect = v("aspect", 0f).coerceIn(-1f, 1f)
        val hw = if (aspect >= 0f) 500f else 500f * (1f + aspect * 0.85f)
        val hh = if (aspect <= 0f) 500f else 500f * (1f - aspect * 0.85f)
        val corner = v("corner", 0.15f).coerceIn(0f, 1f)
        val points = v("points", 5f).roundToInt().coerceIn(3, 16)
        val inner = v("inner", 0.45f).coerceIn(0.05f, 0.95f)

        /** With [unit] = the box the old outline had inside ±1. */
        fun of(kind: ArtShapeKind, vararg p: Pair<String, Float>, unit: FloatArray = floatArrayOf(2f, 2f)) = ArtShape(kind, hw * unit[0], hh * unit[1], mapOf(*p))

        /** Old corners were cut at a fixed 300 of these units, ours at a share of the long edge. */
        fun ArtShape.cut(vararg keys: String): ArtShape {
            val c = (corner * 300f / (max(w, h) / 2f)).coerceIn(0f, 1f)
            return if (c <= 0f) copy(params = params + keys.associateWith { 0f }) else copy(params = params + keys.associateWith { c } + ("soft" to 1f))
        }
        return when (Math.round(v("shape", 0f))) {
            1 -> of(ArtShapeKind.ELLIPSE)
            2 -> of(ArtShapeKind.TRIANGLE).cut("corner")
            3 -> of(ArtShapeKind.STAR, "points" to points.toFloat(), "inner" to inner, unit = ArtShapeOutlines.radialBox(points, inner)).cut("corner", "innerCorner")
            4 -> of(ArtShapeKind.POLYGON, "points" to points.toFloat(), unit = ArtShapeOutlines.radialBox(points, null)).cut("corner")
            5 -> of(ArtShapeKind.HEART, unit = ArtShapeOutlines.heartBox())
            6 -> of(ArtShapeKind.RING, "thickness" to 1f - inner)
            7 -> of(ArtShapeKind.DIAMOND).cut("corner")
            8 -> of(ArtShapeKind.ARROW, "shaft" to inner).cut("corner")
            9 -> of(ArtShapeKind.CROSS, "arm" to inner * 0.7f).cut("corner")
            10 -> (0.55f + 0.4f * inner).let { of(ArtShapeKind.BURST, "points" to points * 2f, "inner" to it, unit = ArtShapeOutlines.radialBox(points * 2, it)) }
            11 -> of(ArtShapeKind.BUBBLE, "corner" to max(corner, 0.25f))
            12 -> of(ArtShapeKind.LINE, "thickness" to 1f, "ends" to corner).copy(h = 2f * max(10f, hh * 0.12f))
            else -> of(ArtShapeKind.RECT, "corner" to corner)
        }
    }

    /** Width : height a new primitive looks best at. */
    fun aspect(kind: ArtShapeKind): Float = when (kind) {
        ArtShapeKind.LINE -> 5f
        ArtShapeKind.WAVE -> 3f
        ArtShapeKind.CLOUD, ArtShapeKind.PARALLELOGRAM, ArtShapeKind.TRAPEZOID -> 1.5f
        ArtShapeKind.ARROW, ArtShapeKind.BUBBLE -> 1.3f
        ArtShapeKind.TRIANGLE, ArtShapeKind.POLYGON -> 1.15f
        ArtShapeKind.DROP -> 0.7f
        ArtShapeKind.MOON -> 0.85f
        else -> 1f
    }

    /** How far a side may be cut at a corner setting of 1: half the shorter edge (a rectangle becomes a pill). */
    internal fun boxCut(w: Float, h: Float) = min(w, h) / 2f
}
