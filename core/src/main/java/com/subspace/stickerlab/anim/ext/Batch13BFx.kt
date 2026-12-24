package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch13BFx() {
    fx(
        ModType.DIGITAL_RAIN_HEAVY, "Digital rain heavy", ModGroup.OVERLAY,
        "Dense falling glyph streams with bright heads.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.HEX_SHIELD_BUBBLE, "Hex shield bubble", ModGroup.OVERLAY,
        "A hex-cell dome that flashes where hit.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SAT_RING, "Orbiting satellites ring", ModGroup.OVERLAY,
        "Small satellites passing in rings.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.GRAVITY_RINGS, "Gravity rings", ModGroup.OVERLAY,
        "Warped grid rings around a mass.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.WORMHOLE_EDGE, "Wormhole tunnel edge", ModGroup.OVERLAY,
        "Swirling tunnel bands around the frame edge.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.COSMIC_LANE, "Cosmic dust lane", ModGroup.OVERLAY,
        "A diagonal band of glittering dust.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.COMET_PAIR, "Comet pair crossing", ModGroup.OVERLAY,
        "Two bright comets passing in opposite directions.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.AWKWARD_SILENCE, "Awkward silence", ModGroup.REACTION,
        "Dots and a crickets-style tumbleweed pass by.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.EVIL_GRIN_AURA, "Evil grin aura", ModGroup.REACTION,
        "A dark purple glow with sharp eyes flashes.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.COLD_SHOULDER_FROST, "Cold shoulder frost", ModGroup.REACTION,
        "Frost creeps in from the edges with a shiver.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BRAIN_FOG, "Brain fog", ModGroup.REACTION,
        "Soft clouds swirl around the element, dimming it.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.EUREKA_SPARK, "Eureka spark", ModGroup.REACTION,
        "A flash with radiating lines and a ringing glint.",
        listOf(amount()), recolor { null },
    )
}
