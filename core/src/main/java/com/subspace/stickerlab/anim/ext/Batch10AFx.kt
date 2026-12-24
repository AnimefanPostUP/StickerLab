package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch10AFx() {
    fx(
        ModType.PROMIST_BLOOM, "Pro-mist bloom", ModGroup.CAMERA,
        "Gentle milky glow with a low-contrast feel.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.VINTAGE_SWIRL, "Vintage lens swirl", ModGroup.CAMERA,
        "Edge sharpness drops with subtle swirl.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CHROMA_EDGE_PULL, "Chromatic edge pull", ModGroup.CAMERA,
        "Edge color fringes growing toward corners.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.FOCUS_HUNTING, "Focus hunting", ModGroup.CAMERA,
        "Sharpness wavers in and out, searching for focus.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.IRIS_PULSE, "Iris pulse", ModGroup.CAMERA,
        "Exposure and depth of field pulse with the aperture.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LENS_CLEAN_WIPE, "Lens cleaning wipe", ModGroup.CAMERA,
        "A cloth wipes a smudge from the lens in an arc.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.FOCUS_RING, "Soft edge focus ring", ModGroup.CAMERA,
        "A visible rotating focus ring with ticks near the edge.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SLOW_SHUTTER_DRAG, "Slow shutter drag", ModGroup.CAMERA,
        "Motion trails stretch behind bright movement.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.REAR_CURTAIN, "Rear curtain flash", ModGroup.CAMERA,
        "Streaks first and a sharp image at the end.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.STROBE_PHOTO, "Strobe photo", ModGroup.CAMERA,
        "Several sharp ghost copies at fixed intervals.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LONG_EXPOSURE_STARS, "Long exposure stars", ModGroup.CAMERA,
        "Star trails in circles on the sky.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.FREEZE_BORDER, "Freeze frame border", ModGroup.CAMERA,
        "A white border and cut that holds a frame.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.AF_BRACKETS, "Autofocus brackets", ModGroup.CAMERA,
        "Green focus boxes hop between spots.",
        listOf(amount()), recolor { null },
    )
}
