package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch6BFx() {
    fx(
        ModType.SUEDE, "Suede", ModGroup.MATERIAL,
        "Matte napped leather that changes shade when brushed.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SNAKESKIN, "Snakeskin", ModGroup.MATERIAL,
        "Overlapping diamond scales with sheen.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CROC_LEATHER, "Crocodile leather", ModGroup.MATERIAL,
        "Embossed square plates with dark seams.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CORK_BOARD, "Cork board", ModGroup.MATERIAL,
        "Speckled tan cork with small holes.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BAMBOO, "Bamboo", ModGroup.MATERIAL,
        "Pale green stalks with ring nodes and vertical grain.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.STRAW_WEAVE, "Straw weave", ModGroup.MATERIAL,
        "Woven pale yellow strands with gaps.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MOSS_FUR, "Moss fur", ModGroup.MATERIAL,
        "Soft green tufts with a velvety top light.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CORAL_REEF, "Coral reef", ModGroup.MATERIAL,
        "Branching porous pink and orange surface.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SEASHELL_RIDGE, "Seashell ridge", ModGroup.MATERIAL,
        "Radial ridges with pearly shading.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BONE_MATERIAL, "Bone", ModGroup.MATERIAL,
        "Pale porous surface with yellowed shadow areas.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.EGGSHELL, "Eggshell", ModGroup.MATERIAL,
        "Smooth speckled shell with hairline cracks.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.HONEYCOMB_MAT, "Honeycomb", ModGroup.MATERIAL,
        "Hex wax cells, partly filled with glowing honey.",
        listOf(amount()), recolor { null },
    )
}
