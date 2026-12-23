package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch2AFx() {
    fx(
        ModType.SPIRAL_PORTRAIT, "Spiral portrait", ModGroup.STYLIZE,
        "One continuous spiral line modulated by brightness.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.HALFTONE_TRIANGLES, "Halftone triangles", ModGroup.STYLIZE,
        "Triangles that scale with brightness on a regular grid.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.TYPO_PORTRAIT, "Typographic portrait", ModGroup.STYLIZE,
        "Letters of varying weight forming the image.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.EMOJI_MOSAIC, "Emoji mosaic", ModGroup.STYLIZE,
        "Small emoji picked by average color.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.COLOR_CHIPS, "Color chip swatches", ModGroup.STYLIZE,
        "A grid of paint-sample cards, each in the local average color.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.COMIC_PANEL_SPLIT, "Comic panel split", ModGroup.STYLIZE,
        "The image divided into angled comic panels with gutters.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MANGA_TONE, "Manga screentone", ModGroup.STYLIZE,
        "Black and white with patterned tone dots and speed hatching.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PULP_COVER, "Pulp cover", ModGroup.STYLIZE,
        "Aged yellow paper, strong inks and offset halftones.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.NEWSPAPER_DOTS, "Newspaper dots", ModGroup.STYLIZE,
        "Coarse black halftone on gray newsprint with ink spread.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.RETRO_AD, "Retro ad", ModGroup.STYLIZE,
        "Fifties flat color with crisp outlines and a slight misprint.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.WANTED_PRINT, "Wanted poster print", ModGroup.STYLIZE,
        "Sepia print on rough paper with torn edges.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PASSPORT_PHOTO, "Passport photo", ModGroup.STYLIZE,
        "Flat flash look with a blue backdrop and stamp overlay.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MUGSHOT_LINES, "Mugshot lines", ModGroup.STYLIZE,
        "Height marks behind the subject with a number board.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SUN_PRINT, "Cyanotype sun print", ModGroup.STYLIZE,
        "White silhouettes against deep blue, with crisp leaf-like edges.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.XRAY_FILM, "X-ray film", ModGroup.STYLIZE,
        "Inverted blue-gray translucency with bone-bright edges.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BAYER_DITHER_WAVE, "Bayer dither wave", ModGroup.STYLIZE,
        "Ordered dither threshold that shifts over time.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BLUE_NOISE_STIPPLE, "Blue noise stipple", ModGroup.STYLIZE,
        "Evenly spread dots for a cleaner stipple look.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.ONE_BIT_SHADED, "One-bit shaded", ModGroup.STYLIZE,
        "Pure black and white with patterned shading.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.TWO_BIT_GRAY, "Two-bit gray", ModGroup.STYLIZE,
        "Only four gray levels with chunky banding.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.ATARI_RASTER_BARS, "Atari raster bars", ModGroup.STYLIZE,
        "Horizontal color bars behind low-res shapes.",
        listOf(amount()), recolor { null },
    )
}
