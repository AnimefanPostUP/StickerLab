package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch2BFx() {
    fx(
        ModType.SPRITE_FLICKER, "Sprite sheet flicker", ModGroup.STYLIZE,
        "Pixel-art sprite with alternate lines vanishing, like old hardware limits.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.TILE_MAP_STYLE, "Tile map style", ModGroup.STYLIZE,
        "Image rebuilt from repeating 8×8 tiles from a small set.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MODE7_FLOOR, "Mode 7 floor", ModGroup.STYLIZE,
        "The picture laid flat and scrolled in a SNES-style perspective.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.ASCII_COLOR_MATRIX, "Ascii color matrix", ModGroup.STYLIZE,
        "Colored characters chosen by brightness.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BRAILLE_DOTS, "Braille dots", ModGroup.STYLIZE,
        "Image rendered in Braille-style 2×4 dot cells.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.HEX_DUMP, "Hex dump", ModGroup.STYLIZE,
        "Rows of hex digits colored by the image.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BINARY_SKIN, "Binary rain skin", ModGroup.STYLIZE,
        "0s and 1s sized by brightness.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PUNCH_CARD, "Punch card", ModGroup.STYLIZE,
        "Holes punched in a tan card in the image's pattern.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.STITCH_CHART, "Cross stitch chart", ModGroup.STYLIZE,
        "Colored grid with symbol markers like a pattern chart.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LEGO_PLATE, "Lego plate", ModGroup.STYLIZE,
        "Round-studded bricks with a limited color palette.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PERLER_MELT, "Perler melt", ModGroup.STYLIZE,
        "Fused beads that sag slightly into each other.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PEGBOARD, "Pegboard", ModGroup.STYLIZE,
        "Colored pegs in holes at different heights.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LED_CUBE, "Led cube", ModGroup.STYLIZE,
        "Dim 3D glowing dots layered with depth.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.FLIP_DISC_BOARD, "Flip disc board", ModGroup.STYLIZE,
        "Black and yellow flipping discs forming the image.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SPLIT_FLAP_IMAGE, "Split-flap image", ModGroup.STYLIZE,
        "Flaps flipping to new tones row by row.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SAND_MANDALA, "Sand mandala", ModGroup.STYLIZE,
        "Grains of colored sand laid in mirrored rings that drift and settle.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SCRATCHBOARD, "Scratchboard art", ModGroup.STYLIZE,
        "Fine white strokes scratched out of a black coated board.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BATIK_CRACKLE, "Batik crackle", ModGroup.STYLIZE,
        "Wax-resist dye with a fine web of dark cracks through flat color.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PAPER_QUILLING, "Paper quilling", ModGroup.STYLIZE,
        "Rolled paper strips curl into coils that fill the shape.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MARBLED_PAPER, "Marbled paper", ModGroup.STYLIZE,
        "Colors combed into feathered swirls like marbled endpapers.",
        listOf(amount()), recolor { null },
    )
}
