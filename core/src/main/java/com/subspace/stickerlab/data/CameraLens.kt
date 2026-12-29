package com.subspace.stickerlab.data

import kotlin.math.exp

/**
 * The Camera's lens ([Element.lens] of [AnimDoc.camera]): how it frames the scene at rest, on top
 * of its motion. Zoom, stretch (scale X / Y), framing (pan) and roll work on the whole picture
 * about the frame center; the fake field of view gives every element a depth (its place in the
 * drawing order plus its own [Transform.depth]): far ones look smaller and move less when the
 * camera moves (parallax), near ones bigger and faster. Backgrounds fill the frame and stay.
 */
object LensSpecs {
    val PARAMS = listOf(
        ParamSpec("zoom", "Zoom", 0.25f, 4f, 1f, track = TrackHint.WIDTH, format = "%.2f×"),
        ParamSpec("scaleX", "Scale X", 0.25f, 3f, 1f, track = TrackHint.WIDTH, format = "%.2f×"),
        ParamSpec("scaleY", "Scale Y", 0.25f, 3f, 1f, track = TrackHint.HEIGHT, format = "%.2f×"),
        ParamSpec("panX", "Frame X", -0.75f, 0.75f, 0f, track = TrackHint.WIDTH, format = "%+.2f"),
        ParamSpec("panY", "Frame Y", -0.75f, 0.75f, 0f, track = TrackHint.HEIGHT, format = "%+.2f"),
        ParamSpec("roll", "Roll", -180f, 180f, 0f, track = TrackHint.ANGLE, format = "%.0f°"),
        ParamSpec("fov", "Field of view (fake depth)", 0f, 1f, 0f, track = TrackHint.VIEW_ANGLE, format = "%.2f"),
        ParamSpec("spread", "Layer spacing (depth by order)", 0f, 2f, 0.5f, track = TrackHint.LAYERS, format = "%.2f", visible = { it("fov") > 0f }),
        ParamSpec("focus", "Focus depth", -2f, 2f, 0f, track = TrackHint.DEPTH, format = "%+.2f", visible = { it("fov") > 0f }),
    )

    /** Per element: how far behind (+) or in front (−) of the focus it is, added to its place in the drawing order. */
    val DEPTH = ParamSpec("depth", "Depth (camera FOV)", -2f, 2f, 0f, track = TrackHint.DEPTH, format = "%+.2f")

    fun param(key: String) = PARAMS.firstOrNull { it.key == key }

    /**
     * Lens key: 1 = parallax instead of depth. Elements keep their size; their depth only changes
     * how much of the camera's movement they follow.
     */
    const val PARALLAX = "parallax"

    fun parallax(lens: Map<String, Float>) = (lens[PARALLAX] ?: 0f) > 0.5f

    /** Lens key: 1 = the parallax the other way round: the further away, the more it moves with the camera. */
    const val INVERT = "parallaxInvert"

    fun inverted(lens: Map<String, Float>) = parallax(lens) && (lens[INVERT] ?: 0f) > 0.5f

    /** [depthScale] as [lens] has it: turned round for the inverted parallax ([INVERT]). */
    fun scaleFor(lens: Map<String, Float>, fov: Float, depth: Float, focus: Float): Float = depthScale(if (inverted(lens)) -fov else fov, depth, focus)

    /** True when the lens changes nothing (no zoom, stretch, framing, roll or depth). */
    fun isDefault(lens: Map<String, Float>) = PARAMS.all { p -> p.key in DEPTH_ONLY || (lens[p.key] ?: p.default) == p.default }

    /** Settings that only matter with a field of view. */
    private val DEPTH_ONLY = setOf("spread", "focus")

    /**
     * How much bigger an element at [depth] looks than one at the [focus] depth, for the field of
     * view [fov] (0 = none: every depth looks the same). Like a pinhole camera, but smooth and
     * never flipping: wider = depth matters more.
     */
    fun depthScale(fov: Float, depth: Float, focus: Float): Float = exp(-1.4f * fov * (depth - focus))

    /**
     * The depth an element gets from its place in the drawing order: [order] 0 = the back
     * (+[spread], far), 1 = the front (−[spread], near). Its own depth is added to this.
     */
    fun layerDepth(spread: Float, order: Float): Float = spread * (1f - 2f * order)
}

/**
 * Every element's depth as the camera's field of view sees it (see [LensSpecs]): its place in
 * the drawing order ([LensSpecs.layerDepth]) plus its own [Transform.depth] and its parents'.
 * The same as the renderer uses, for showing and editing depth (Layers › Depth).
 */
object SceneDepth {
    /**
     * The depth the camera takes as zero (its own size and movement): the chosen element's
     * ([Element.zeroAt] of the camera), else the fixed "focus" value.
     */
    fun zero(doc: AnimDoc): Float = doc.camera.zeroAt?.let { id -> all(doc)[id] } ?: doc.camera.lensValue("focus")

    /** [el]'s own depth plus its parents' (a group's depth carries its content). */
    fun own(doc: AnimDoc, el: Element): Float {
        var d = 0f
        var cur: Element? = el
        var guard = 0
        while (cur != null && guard++ < 64) {
            d += cur.transform.depth
            cur = doc.element(cur.parentId)
        }
        return d
    }

    /**
     * Depth by element id. Drawn elements (shown, not backgrounds) are spread by their place in
     * the drawing order; backgrounds sit at the very back; containers and hidden elements have
     * only their own depth (they take no place in the order).
     */
    fun all(doc: AnimDoc): Map<String, Float> {
        val spread = doc.camera.lensValue("spread")
        val drawn = doc.drawOrder().filter { it.kind.draws && it.kind != ElementKind.BACKGROUND && doc.shown(it) }
        val n = drawn.size
        val out = HashMap<String, Float>(doc.elements.size)
        drawn.forEachIndexed { i, e -> out[e.id] = LensSpecs.layerDepth(spread, if (n > 1) i / (n - 1f) else 0.5f) + own(doc, e) }
        for (e in doc.elements) {
            if (e.id in out || e.kind == ElementKind.CAMERA) continue
            out[e.id] = own(doc, e) + if (e.kind == ElementKind.BACKGROUND) LensSpecs.layerDepth(spread, 0f) else 0f
        }
        return out
    }
}
