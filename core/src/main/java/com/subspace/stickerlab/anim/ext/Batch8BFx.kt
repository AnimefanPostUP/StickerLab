package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch8BFx() {
    fx(
        ModType.DEBOSSED_LEATHER, "Debossed leather", ModGroup.MATERIAL,
        "Pressed-in image on brown leather with dark edges.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.GOLD_LEAF, "Gold leaf", ModGroup.MATERIAL,
        "Thin cracked gold flakes with uneven coverage.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PORCELAIN, "Porcelain", ModGroup.MATERIAL,
        "Smooth white glaze with fine crackle and blue painted accents.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CARD_FLIP_GRID, "Card flip grid", ModGroup.TRANSITION,
        "Many small cards flip over to show the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PAGE_TURN_BOOK, "Page turn book", ModGroup.TRANSITION,
        "A page turns over, showing the element underneath.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BLINDS_PULL, "Window blinds pull", ModGroup.TRANSITION,
        "Roller blinds roll up with a slight swing.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.GARAGE_DOOR, "Garage door", ModGroup.TRANSITION,
        "Panels roll up in segments.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.ELEVATOR_DOORS, "Elevator doors", ModGroup.TRANSITION,
        "Metal doors slide apart.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SPIN_DOOR, "Theater spin door", ModGroup.TRANSITION,
        "A rotating door swings the element in.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.ZOOM_THROUGH_HOLE, "Zoom through hole", ModGroup.TRANSITION,
        "The camera dives through a circle into the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.WHIP_CUT_LEFT, "Whip cut left", ModGroup.TRANSITION,
        "Blurry rapid pan reveals the element at the end.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.DOLLY_REVEAL, "Dolly reveal", ModGroup.TRANSITION,
        "The element comes from far away with perspective growth.",
        listOf(amount()), recolor { null },
    )
}
