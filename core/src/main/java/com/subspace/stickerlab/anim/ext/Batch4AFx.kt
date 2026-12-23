package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch4AFx() {
    fx(
        ModType.CHISEL_BEVEL, "Chisel bevel", ModGroup.LIGHT,
        "Sharp angled edge facets with hard highlights.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.STICKER_PEEL_EDGE, "Sticker peel edge", ModGroup.LIGHT,
        "A white die-cut border with a lifted corner shading.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.TORN_EDGE_SHAPE, "Torn edge", ModGroup.LIGHT,
        "The outline becomes ragged like torn paper.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.STAMP_PERF, "Stamp perforation", ModGroup.LIGHT,
        "Postage-stamp scalloped holes along the edge.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.INNER_STROKE_PULSE, "Inner stroke pulse", ModGroup.LIGHT,
        "A stroke inside the edge that breathes in thickness.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SKETCHY_OUTLINE, "Sketchy outline wobble", ModGroup.LIGHT,
        "A hand-drawn double outline that redraws each beat.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.GRADIENT_OUTLINE, "Gradient outline", ModGroup.LIGHT,
        "Outline color blends around the shape through a gradient.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.OUTLINE_DASH_SPIN, "Outline gap dashes", ModGroup.LIGHT,
        "Dashes marching around the contour.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.DUP_OUTLINE, "Offset duplicate outline", ModGroup.LIGHT,
        "A second outline drawn off to the side in another color.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.NOTCH_OUTLINE, "Notched outline", ModGroup.LIGHT,
        "Bites and gaps cut into the outline.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BARBED_OUTLINE, "Barbed outline", ModGroup.LIGHT,
        "Small spikes along the contour like barbed wire.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PILLOW_SHADING, "Pillow shading", ModGroup.LIGHT,
        "Brightness rising smoothly toward the shape's center.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CUTOUT_EMBOSS, "Cutout emboss", ModGroup.LIGHT,
        "The shape appears punched through a thick sheet.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LAYER_SANDWICH, "Layer sandwich", ModGroup.LIGHT,
        "Several scaled outlines stacked as paper layers.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.NEON_TUBE_BEND, "Neon tube bend", ModGroup.LIGHT,
        "Outline drawn as bent glass tube with end caps.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CHALK_OUTLINE, "Chalk outline body", ModGroup.LIGHT,
        "Dusty white outline as if drawn on the ground.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.STITCHED_PATCH, "Stitched patch", ModGroup.LIGHT,
        "A felt-patch look with a stitched border.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BUBBLE_WRAP_EDGE, "Bubble wrap edge", ModGroup.LIGHT,
        "Inflated blisters lined along the edge.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MELTED_EDGE, "Melted edge", ModGroup.LIGHT,
        "The lower edge sags in drips that retract.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SUNKEN_PRINT, "Sunken print", ModGroup.LIGHT,
        "The image looks pressed into the surface.",
        listOf(amount()), recolor { null },
    )
}
