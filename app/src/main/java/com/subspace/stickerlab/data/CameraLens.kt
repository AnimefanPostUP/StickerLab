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
        ParamSpec("fov", "Field of view (fake depth)", 0f, 1f, 0f, format = "%.2f"),
        ParamSpec("spread", "Depth by layer order", 0f, 1f, 0.5f, format = "%.2f", visible = { it("fov") > 0f }),
        ParamSpec("focus", "Focus depth", -1f, 1f, 0f, format = "%+.2f", visible = { it("fov") > 0f }),
    )

    /** Per element: how far behind (+) or in front (−) of the focus it is, added to its place in the drawing order. */
    val DEPTH = ParamSpec("depth", "Depth (camera FOV)", -1f, 1f, 0f, format = "%+.2f")

    fun param(key: String) = PARAMS.firstOrNull { it.key == key }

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
}
