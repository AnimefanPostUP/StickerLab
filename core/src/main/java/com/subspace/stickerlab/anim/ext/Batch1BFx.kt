package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch1BFx() {
    fx(
        ModType.VORONOI_STAINED, "Voronoi stained", ModGroup.STYLIZE,
        "Irregular cells filled with the average color, black borders.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.DELAUNAY_SHARDS, "Delaunay shards", ModGroup.STYLIZE,
        "Triangulated facets shaded by color, slightly shifting.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.HEX_TILE_SHIFT, "Hex tile shift", ModGroup.STYLIZE,
        "Hex cells each take the average color and breathe in size.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SPIROGRAPH_LINES, "Spirograph lines", ModGroup.STYLIZE,
        "Overlapping looping curves colored by the image.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.WIRE_SPHERE, "Wire sphere", ModGroup.STYLIZE,
        "A rotating wireframe globe sampling the image's colors.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LISSAJOUS_SCRIBBLE, "Lissajous scribble", ModGroup.STYLIZE,
        "A tangle of curves drawn in the image's colors.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PERLIN_CONTOURS, "Perlin contours", ModGroup.STYLIZE,
        "Wobbling topographic lines over smooth noise.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.REACTION_DIFFUSION_SKIN, "Reaction diffusion skin", ModGroup.STYLIZE,
        "Coral-like patterns grown from the image's edges.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CELLULAR_AUTOMATA, "Cellular automata", ModGroup.STYLIZE,
        "A rule-based evolving grid seeded by the image.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LSYSTEM_BRANCHES, "L-system branches", ModGroup.STYLIZE,
        "Fractal branches growing from bright points.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.TRUCHET_TILES, "Truchet tiles", ModGroup.STYLIZE,
        "Quarter-circle tiles flipped by brightness, forming flowing curves.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MAZE_RENDER, "Maze render", ModGroup.STYLIZE,
        "The image as the walls of a generated maze.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.DOT_GRID_WAVES, "Dot grid waves", ModGroup.STYLIZE,
        "Dots of varying size laid on a wave-distorted grid.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LINE_SCAN_PORTRAIT, "Line scan portrait", ModGroup.STYLIZE,
        "Wavering horizontal lines whose amplitude follows brightness.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CONCENTRIC_PORTRAIT, "Concentric circles portrait", ModGroup.STYLIZE,
        "Rings with thickness from brightness, centered on the image.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.KANTHA_QUILT, "Kantha quilting", ModGroup.STYLIZE,
        "Rows of running stitches ripple across layered cloth in the picture's colors.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.IKAT_WEAVE, "Ikat blur weave", ModGroup.STYLIZE,
        "Dyed threads slip sideways, giving every color edge a feathered ikat fringe.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LATCH_HOOK_RUG, "Latch hook rug", ModGroup.STYLIZE,
        "Short looped yarn tufts in a knotted grid that sway a little.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MACRAME_KNOTS, "Macrame knots", ModGroup.STYLIZE,
        "The picture tied out of diagonal cords with a knot at every crossing.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SASHIKO_PANEL, "Sashiko panel", ModGroup.STYLIZE,
        "White geometric running stitches on indigo cloth, denser where the picture is bright.",
        listOf(amount()), recolor { null },
    )
}
