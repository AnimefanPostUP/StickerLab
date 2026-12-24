package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch9AFx() {
    fx(
        ModType.POP_UP_BOOK, "Pop-up book", ModGroup.TRANSITION,
        "The element unfolds upright like a pop-up page.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SLOT_SPIN, "Slot machine spin", ModGroup.TRANSITION,
        "Vertical reels spin and stop on the image.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CUBE_TURN, "Cube turn", ModGroup.TRANSITION,
        "The element appears on the next face of a rotating cube.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CYL_UNROLL, "Cylinder unroll", ModGroup.TRANSITION,
        "The picture unrolls like a scroll.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.RUBBER_SNAP_IN, "Rubber band snap in", ModGroup.TRANSITION,
        "Stretches in from the side and snaps into place.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.TRAMPOLINE_RISE, "Trampoline rise", ModGroup.TRANSITION,
        "Bounces up from below with decreasing hops.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PARACHUTE_DROP, "Parachute drop", ModGroup.TRANSITION,
        "Floats down with a sway and settles.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MAGNET_SNAP, "Magnet snap", ModGroup.TRANSITION,
        "Pieces fly together from all sides.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PROGRESSIVE_JPEG, "Progressive jpeg", ModGroup.TRANSITION,
        "The image sharpens from huge blocks to full detail.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CHANNEL_STAGGER_IN, "Channel stagger in", ModGroup.TRANSITION,
        "Red, green and blue appear at different moments.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.WIRE_TO_SOLID, "Wireframe to solid", ModGroup.TRANSITION,
        "Outline lines appear first and then fill with color.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.HOLOGRAM_BOOT, "Hologram boot", ModGroup.TRANSITION,
        "Flickering cyan lines assemble into the picture.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PIXEL_SORT_RESOLVE, "Pixel sort resolve", ModGroup.TRANSITION,
        "Sorted streaks gradually return to the original.",
        listOf(amount()), recolor { null },
    )
}
