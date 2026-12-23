package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch3BFx() {
    fx(
        ModType.LIGHT_CURTAIN, "Light curtain", ModGroup.LIGHT,
        "Vertical translucent bands drifting sideways.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.TYNDALL_BEAM, "Tyndall beam", ModGroup.LIGHT,
        "A thin visible laser-like beam through haze.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BACKLIT_SMOKE, "Back-lit smoke", ModGroup.LIGHT,
        "Smoke clouds lit with bright edges from behind.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CREPUSCULAR_BURST, "Crepuscular burst", ModGroup.LIGHT,
        "Rays radiate out from behind the element's edge.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SPOT_CONE_PAIR, "Spot cone pair", ModGroup.LIGHT,
        "Two crossing beams from the corners.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.INFLATE_BEVEL, "Inflate bevel", ModGroup.LIGHT,
        "Edges rounded and lit like a pillow.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SUNDOG_PAIR, "Sundog pair", ModGroup.LIGHT,
        "Two bright rainbow-tinged spots flank the element on a faint ring.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.ICE_PILLARS, "Light pillars night", ModGroup.LIGHT,
        "Thin colored columns stand in cold air around the element and waver.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.AURORA_BACKLIGHT, "Aurora backlight", ModGroup.LIGHT,
        "Slow curtains of green and violet light hang behind the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.FIREFLY_HALO, "Fireflies halo", ModGroup.LIGHT,
        "Small warm lights wander around the outline and blink.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MOONBOW_ARC, "Moonbow arc", ModGroup.LIGHT,
        "A pale soft rainbow arc stands over the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.GLORY_RINGS, "Glory rings", ModGroup.LIGHT,
        "Faint colored rings centered behind the element, breathing outward.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.HORIZON_FLASH, "Green flash horizon", ModGroup.LIGHT,
        "A low glow sweeps along a horizon under the element and flashes green.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.ZODIACAL_LIGHT, "Zodiacal cone", ModGroup.LIGHT,
        "A tall slanted cone of faint dawn light with dust in it.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LANTERN_GLOW, "Lantern swarm glow", ModGroup.LIGHT,
        "Soft paper-lantern orbs rise behind the element and light its rim.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BIOLUME_WAKE, "Bioluminescent wake", ModGroup.LIGHT,
        "Blue-green sparks trail around the outline like disturbed plankton.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.IRIDESCENT_CLOUD, "Iridescent cloud", ModGroup.LIGHT,
        "Mother-of-pearl colored wisps drift behind the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SUN_GLADE, "Sun glade path", ModGroup.LIGHT,
        "A shimmering path of glitter runs down from the element like sun on water.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.EMBER_UPLIGHT, "Ember updraft light", ModGroup.LIGHT,
        "Glowing motes rise from below and warm the lower edge.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.TWILIGHT_WEDGE, "Twilight wedge", ModGroup.LIGHT,
        "Layered dusk bands of color fan out from below the element.",
        listOf(amount()), recolor { null },
    )
}
