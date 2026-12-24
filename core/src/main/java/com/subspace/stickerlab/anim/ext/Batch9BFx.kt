package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch9BFx() {
    fx(
        ModType.VECTOR_TRACE_IN, "Vector trace in", ModGroup.TRANSITION,
        "Lines draw the outline and color fills afterwards.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CUT_PAPER_ASSEMBLE, "Cut-paper assemble", ModGroup.TRANSITION,
        "Paper shapes slide in and join up.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.ZOOM_BLUR_POP, "Zoom blur pop", ModGroup.TRANSITION,
        "Starts as a streaky zoom blur that snaps sharp.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.RACK_FOCUS_BOUNCE, "Rack focus bounce", ModGroup.CAMERA,
        "Focus alternates between near and far areas.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SOFTFOCUS_PULL, "Soft focus bloom pull", ModGroup.CAMERA,
        "A dreamy blur that sharpens on cue.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MACRO_DEPTH, "Macro depth", ModGroup.CAMERA,
        "Very shallow depth of field with strong blur.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.TILTSHIFT_MINI, "Tilt shift miniature", ModGroup.CAMERA,
        "Blurred top and bottom bands that sweep.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SWIRLY_BOKEH, "Swirly bokeh lens", ModGroup.CAMERA,
        "Edge blur twisted into a spinning swirl.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CATEYE_BOKEH, "Cat eye bokeh", ModGroup.CAMERA,
        "Out-of-focus lights shaped like lens-clipped ellipses.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.ANAMORPHIC_STREAKS, "Anamorphic streaks blue", ModGroup.CAMERA,
        "Horizontal blue flares from bright points.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.STARFILTER, "Starfilter lens", ModGroup.CAMERA,
        "Bright points get cross-shaped spikes.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.DIFFUSION_FILTER, "Diffusion filter", ModGroup.CAMERA,
        "Glow halos around highlights with softened contrast.",
        listOf(amount()), recolor { null },
    )
}
