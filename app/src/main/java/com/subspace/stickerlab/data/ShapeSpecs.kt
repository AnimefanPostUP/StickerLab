package com.subspace.stickerlab.data

/**
 * The settings of a Shape element (values by key in [Element.shape], colors in
 * [Element.shapeColors]): which shape, its proportions and corners, fill and outline. The shape
 * is drawn into a picture like a text, so effects, motion and anchors work on it as on a sticker.
 */
object ShapeSpecs {
    val SHAPES = listOf("Rectangle", "Circle", "Triangle", "Star", "Polygon", "Heart", "Ring", "Diamond", "Arrow", "Cross", "Burst", "Speech bubble", "Line")
    const val RECT = 0; const val CIRCLE = 1; const val TRIANGLE = 2; const val STAR = 3; const val POLYGON = 4; const val HEART = 5
    const val RING = 6; const val DIAMOND = 7; const val ARROW = 8; const val CROSS = 9; const val BURST = 10; const val BUBBLE = 11; const val LINE = 12

    private fun f(key: String, label: String, min: Float, max: Float, def: Float, track: TrackHint = TrackHint.PLAIN, format: String? = null, visible: ((key: (String) -> Float) -> Boolean)? = null) =
        ParamSpec(key, label, min, max, def, ParamKind.FLOAT, track = track, format = format, visible = visible)

    private fun shapeIn(vararg s: Int): (key: (String) -> Float) -> Boolean = { k -> Math.round(k("shape")) in s }

    val params: List<ParamSpec> = listOf(
        ParamSpec("shape", "Shape", 0f, (SHAPES.size - 1).toFloat(), 0f, ParamKind.CHOICE, SHAPES, visible = { false }),
        f("aspect", "Width : height", -1f, 1f, 0f, TrackHint.WIDTH, "%+.2f"),
        f("corner", "Rounded corners", 0f, 1f, 0.15f, TrackHint.SOFTNESS, visible = shapeIn(RECT, TRIANGLE, POLYGON, DIAMOND, ARROW, CROSS, BUBBLE, STAR)),
        ParamSpec("points", "Points", 3f, 16f, 5f, ParamKind.INT, track = TrackHint.PLAIN, format = "%.0f", visible = shapeIn(STAR, POLYGON, BURST)),
        f("inner", "Inner size", 0.05f, 0.95f, 0.45f, TrackHint.WIDTH, visible = shapeIn(STAR, RING, BURST, ARROW, CROSS)),
        f("stroke", "Outline", 0f, 1f, 0f, TrackHint.WIDTH),
        ParamSpec("fill", "Filled", 0f, 1f, 1f, ParamKind.BOOL),
        f("rotate", "Turn shape", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°"),
    )
    val colors: List<ColorSpec> = listOf(
        ColorSpec("fill", "Fill", 0xFFFFD43B.toInt()),
        ColorSpec("stroke", "Outline", 0xFF000000.toInt()),
    )

    fun param(key: String) = params.firstOrNull { it.key == key }
    fun color(key: String) = colors.firstOrNull { it.key == key }
}
