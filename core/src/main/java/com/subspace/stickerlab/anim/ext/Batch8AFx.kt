package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch8AFx() {
    fx(
        ModType.CHAIN_LINK_WEAVE, "Chain link weave", ModGroup.MATERIAL,
        "Diamond wire mesh with highlights on each link.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CHAINMAIL, "Chainmail", ModGroup.MATERIAL,
        "Small interlocked metal rings.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CARBON_FIBER, "Carbon fiber", ModGroup.MATERIAL,
        "Black woven twill with a shifting glossy sheen.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SILICON_WAFER, "Circuit silicon", ModGroup.MATERIAL,
        "Rainbow-reflective chip surface with tiny geometry.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.NEON_ACRYLIC, "Neon acrylic sign", ModGroup.MATERIAL,
        "Edge-lit transparent plastic with a glowing outline.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LED_STRIP_WRAP, "Led strip wrap", ModGroup.MATERIAL,
        "Rows of tiny lit LEDs on a dark base.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PAPER_BAG, "Paper bag", ModGroup.MATERIAL,
        "Crinkled kraft paper with soft folds.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.TISSUE_PAPER, "Tissue paper", ModGroup.MATERIAL,
        "Thin translucent layers with crumpled lines.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.ORIGAMI_FOIL, "Origami foil", ModGroup.MATERIAL,
        "Folded shiny paper with sharp creases.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.WALLPAPER_PEEL, "Wallpaper peeling", ModGroup.MATERIAL,
        "Faded printed paper curling from the walls.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.GRAFFITI_WALL, "Graffiti wall", ModGroup.MATERIAL,
        "Rough concrete with layered spray tags.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CHALK_PAVEMENT, "Chalk pavement", ModGroup.MATERIAL,
        "Bright chalk lines on gray concrete.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.EMBOSSED_SEAL, "Embossed seal", ModGroup.MATERIAL,
        "Paper stamped with raised shapes and no ink.",
        listOf(amount()), recolor { null },
    )
}
