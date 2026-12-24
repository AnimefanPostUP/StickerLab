package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch12AFx() {
    fx(
        ModType.TORN_CORNER_OVERLAY, "Torn corner overlay", ModGroup.OVERLAY,
        "A paper corner curling off, with a shadow.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.TAPE_CROSSES, "Tape strips crosses", ModGroup.OVERLAY,
        "Pieces of tape crossing the corners.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.POLAROID_STACK_EDGE, "Polaroid stack edge", ModGroup.OVERLAY,
        "Photos peeking from behind the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.STICKER_SHEET_BORDER, "Sticker sheet border", ModGroup.OVERLAY,
        "Peeled sticker backing and die-cut lines around the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SPROCKET_ROLL, "Film border sprockets roll", ModGroup.OVERLAY,
        "Perforated edges scrolling vertically.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.STICKY_CLOUD, "Sticky notes cloud", ModGroup.OVERLAY,
        "Many tiny notes flutter around.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PLANE_SQUADRON, "Paper airplanes squadron", ModGroup.OVERLAY,
        "A V-formation of paper planes crossing.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PEARL_POUR, "Bubble tea pearls", ModGroup.OVERLAY,
        "Dark pearls bouncing across the bottom.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LANTERN_SKY, "Lantern festival sky", ModGroup.OVERLAY,
        "Many glowing lanterns rising slowly.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.FAIRY_STRING, "Fairy lights string", ModGroup.OVERLAY,
        "A swagged string of tiny twinkling bulbs.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.DISCO_DOTS, "Disco dots wall", ModGroup.OVERLAY,
        "A grid of colored light spots sliding.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BEAM_GRID_FLOOR, "Beam grid floor", ModGroup.OVERLAY,
        "A glowing grid rushing toward the viewer.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.NEON_SIGNS_STACK, "Neon signs stack", ModGroup.OVERLAY,
        "Arrow, star and bolt signs flickering at the sides.",
        listOf(amount()), recolor { null },
    )
}
