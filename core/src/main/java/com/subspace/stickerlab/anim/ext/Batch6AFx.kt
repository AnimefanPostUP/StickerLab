package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch6AFx() {
    fx(
        ModType.COLOR_ECHO, "Color echo", ModGroup.COLOR,
        "Each channel is delayed differently in time, leaving color trails on motion.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.STAINED_TINT, "Stained tint", ModGroup.COLOR,
        "A translucent color wash with irregular blotchy edges.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SCREEN_DOOR, "Screen door effect", ModGroup.FILTER,
        "A fine visible grid between pixels, like a low-res VR headset.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SUBPIXEL_STRIPES, "Subpixel stripes", ModGroup.FILTER,
        "Each pixel shown as red, green and blue vertical stripes.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.OLED_GHOST, "Oled burn ghost", ModGroup.FILTER,
        "A faint stuck image remains over the picture.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.OVERCOMPRESSED, "Over-compressed stream", ModGroup.FILTER,
        "Blocky smoothing and color smear, like a low-bitrate stream.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.VELVET, "Velvet", ModGroup.MATERIAL,
        "Deep soft cloth with edge-bright rim light.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SATIN, "Satin", ModGroup.MATERIAL,
        "Smooth fabric with long flowing sheen.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CORDUROY, "Corduroy", ModGroup.MATERIAL,
        "Vertical ridged fabric with soft shading.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BURLAP, "Burlap", ModGroup.MATERIAL,
        "Coarse woven sack texture with loose threads.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.WOOL_YARN, "Wool yarn", ModGroup.MATERIAL,
        "Fuzzy twisted threads following the shape.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CROCHET, "Crochet", ModGroup.MATERIAL,
        "Looped yarn stitches in rows with little gaps.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.TERRY_TOWEL, "Terry towel", ModGroup.MATERIAL,
        "Loops of cotton with soft shadow between them.",
        listOf(amount()), recolor { null },
    )
}
