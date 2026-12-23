package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch1AFx() {
    fx(
        ModType.DUOTONE_OFFSET, "Duotone print offset", ModGroup.STYLIZE,
        "Two ink layers slightly offset from each other.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MESH_POSTER, "Gradient mesh poster", ModGroup.STYLIZE,
        "Smooth blended color blobs inside flat shapes.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SWISS_GRID, "Swiss grid poster", ModGroup.STYLIZE,
        "A strict grid of blocks of flat color, with large margins.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BAUHAUS_SHAPES, "Bauhaus shapes", ModGroup.STYLIZE,
        "Circles, triangles and squares arranged over the image in primary colors.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MEMPHIS_CONFETTI, "Memphis confetti", ModGroup.STYLIZE,
        "Squiggles, dots and triangles floating over the picture.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.VAPOR_GRID_SKIN, "Vaporwave grid skin", ModGroup.STYLIZE,
        "A pink and cyan perspective grid blended into dark areas.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BRUTALIST_BLOCK, "Brutalist block", ModGroup.STYLIZE,
        "Heavy gray concrete-colored blocks with stark shadows.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.RISO_MISPRINT, "Risograph misprint", ModGroup.STYLIZE,
        "Layers of ink drifting out of register.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.POSTER_BLEED, "Letterbox poster border", ModGroup.STYLIZE,
        "Cut-off crop marks and registration targets at the corners.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.ISO_CUBES, "Isometric cubes", ModGroup.STYLIZE,
        "The image rebuilt from small isometric cubes of different heights.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PIXEL_ISO, "Pixel isometric", ModGroup.STYLIZE,
        "Isometric tile blocks colored by the image.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.VOXEL_TOWERS, "Voxel towers", ModGroup.STYLIZE,
        "Columns of height proportional to brightness.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BARCODE_ART, "Bar code art", ModGroup.STYLIZE,
        "The image as vertical bars whose width follows brightness.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.QR_MOSAIC, "Qr mosaic", ModGroup.STYLIZE,
        "Black and white squares in a QR-code-like pattern.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CIRCUIT_SKIN, "Circuit board skin", ModGroup.STYLIZE,
        "Traces and solder pads drawn from the image's edges.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BLUEPRINT_NOTES, "Blueprint annotated", ModGroup.STYLIZE,
        "Dimension lines and callouts over a blue technical drawing.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.TOPO_MAP, "Topographic map", ModGroup.STYLIZE,
        "Brightness as elevation, drawn with labeled contour lines.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SHEET_MUSIC, "Sheet music lines", ModGroup.STYLIZE,
        "Five-line staves with note heads placed on bright spots.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SEISMOGRAPH, "Seismograph trace", ModGroup.STYLIZE,
        "Scrolling jagged lines with amplitude from brightness.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.THERMAL_CAMERA_PAL, "Thermal camera palette", ModGroup.STYLIZE,
        "Rainbow thermal-imaging palette with crosshair readout.",
        listOf(amount()), recolor { null },
    )
}
