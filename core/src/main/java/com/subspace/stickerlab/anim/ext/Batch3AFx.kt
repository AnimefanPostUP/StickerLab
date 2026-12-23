package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch3AFx() {
    fx(
        ModType.STACKED_SHADOWS, "Stacked shadows", ModGroup.LIGHT,
        "Several offset flat shadows in fading colors.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CUTOUT_SHADOW, "Cutout shadow", ModGroup.LIGHT,
        "A shadow that only shows where it would hit a background.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CONTACT_SHADOW, "Contact shadow", ModGroup.LIGHT,
        "A tight dark smudge right under the bottom edge.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.FLOATING_SHADOW, "Floating shadow", ModGroup.LIGHT,
        "A soft shadow that grows smaller as the element rises.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.COLOR_SHADOW, "Color shadow", ModGroup.LIGHT,
        "A shadow colored by the image rather than black.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PIXEL_SHADOW, "Hard pixel shadow", ModGroup.LIGHT,
        "A crisp stair-step shadow in a flat color.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.DASHED_SHADOW, "Dashed shadow", ModGroup.LIGHT,
        "A shadow made of short strokes like a technical drawing.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.HATCHED_SHADOW, "Hatched shadow", ModGroup.LIGHT,
        "Diagonal hatch lines fill the shadow area.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.FAKE_AO, "Ambient occlusion fake", ModGroup.LIGHT,
        "Darkening in creases and tight corners.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LIGHT_WRAP, "Light wrap", ModGroup.LIGHT,
        "Background light bleeds slightly around the element's edge.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SOFT_PENUMBRA, "Soft penumbra", ModGroup.LIGHT,
        "A shadow that blurs more with distance from the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CAST_WALL, "Cast silhouette wall", ModGroup.LIGHT,
        "A large dark silhouette projected on a wall behind.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.FLOOR_REFLECT_BLUR, "Reflection floor blur", ModGroup.LIGHT,
        "A mirrored copy below that fades and blurs with distance.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BEAMS_DUST, "Window beams dust", ModGroup.LIGHT,
        "Slanted light shafts with floating bright specks.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.WATER_SHAFTS, "Underwater shafts", ModGroup.LIGHT,
        "Wavering light shafts coming from the top.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CANOPY_LIGHT, "Forest canopy light", ModGroup.LIGHT,
        "Dappled shafts through leaves with slow movement.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CATHEDRAL_SHAFT, "Cathedral shaft", ModGroup.LIGHT,
        "One broad dusty beam from a high window.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SEARCH_FOG, "Searchlight fog", ModGroup.LIGHT,
        "A cone of light cutting through a hazy layer.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LAMP_CONE, "Lamp cone", ModGroup.LIGHT,
        "A downward cone of warm light that sways slightly.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SUN_PILLAR, "Sun pillar", ModGroup.LIGHT,
        "A vertical column of light rising above a bright point.",
        listOf(amount()), recolor { null },
    )
}
