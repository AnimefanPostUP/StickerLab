package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch4BFx() {
    fx(
        ModType.RIMLIT_CUTOUT, "Rimlit cutout", ModGroup.LIGHT,
        "A flat cutout lit only along its edge.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.COIN_RIM, "Coin rim", ModGroup.LIGHT,
        "A raised ridged rim with tiny notches.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.INK_BLOT_HALO, "Ink blot halo", ModGroup.LIGHT,
        "Irregular ink spill around the shape.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.DOORWAY_GLOW, "Doorway glow", ModGroup.LIGHT,
        "A bright rectangular portal outline behind the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.HALO_RING_TILTED, "Halo ring tilted", ModGroup.LIGHT,
        "An elliptical ring that orbits at an angle.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.POLY_FRAME_MORPH, "Polygon frame morph", ModGroup.LIGHT,
        "A frame that morphs from triangle to hexagon to circle.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LASER_TRACE_EDGE, "Laser trace edge", ModGroup.LIGHT,
        "A bright point races around the outline leaving a cooling trail.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PLASMA_CORONA, "Plasma corona", ModGroup.LIGHT,
        "Restless tongues of plasma lick out from the whole outline.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.FROSTED_RIM, "Frosted rim", ModGroup.LIGHT,
        "A band of sparkling ice crystals grows and melts along the edge.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.INTERFERENCE_EDGE, "Interference edge", ModGroup.LIGHT,
        "Thin-film color fringes ripple along concentric bands outside the shape.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.RIBBON_HALO, "Ribbon halo", ModGroup.LIGHT,
        "Two twisting light ribbons weave around the contour.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.GHOST_CONTOURS, "Ghost contours", ModGroup.LIGHT,
        "Thin copies of the outline expand in steps and fade like sonar.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BULB_STUDS, "Bulb studs", ModGroup.LIGHT,
        "Round lamps set into the inner edge that chase each other.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.GILDED_SWEEP, "Gilded edge sweep", ModGroup.LIGHT,
        "A gold leaf border with a highlight that travels round it.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PINSTRIPE_AURA, "Pinstripe aura", ModGroup.LIGHT,
        "Fine concentric lines in two colors surround the shape.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SHARD_HALO, "Shard halo", ModGroup.LIGHT,
        "Angular crystal spikes of light radiate from the contour.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.DRIP_LIGHT, "Drip light", ModGroup.LIGHT,
        "Glowing liquid beads run down from the lower edge and fade.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.EDGE_EQUALIZER, "Edge spectrograph", ModGroup.LIGHT,
        "Light bars stand out from the outline and bounce like an equalizer.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.ATMOS_RIM, "Depth fade rim", ModGroup.LIGHT,
        "Edges fade into a tinted haze so the middle stands forward.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.VENETIAN_LIGHT, "Venetian light", ModGroup.LIGHT,
        "Bands of light and shade from window blinds slide across the element.",
        listOf(amount()), recolor { null },
    )
}
